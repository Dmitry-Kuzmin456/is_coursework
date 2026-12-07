package ru.remkomstroy.service.tender;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.PlanRepository;
import ru.remkomstroy.repo.RepairRepository;
import ru.remkomstroy.repo.TenderRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.plan.DependencyPlanner;
import ru.remkomstroy.service.plan.PlanDataMapper;
import ru.remkomstroy.service.validation.Inputs;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class TenderService {

    public record Create(String name, List<Long> workIds, Instant deadline) {}

    public record InvitationResponse(Boolean accepted, String reason) {}

    public record TenderInvitation(
            long tenderId, String name, Instant deadline, String status, String reason) {}

    public record Offer(
            BigDecimal price, Integer durationDays, LocalDate startDate, Integer warrantyMonths) {}

    public record Opened(long tenderId, int invitationCount) {}

    public record Ranking(long runId, List<BidRanking.Result> results) {}

    public record AwardPreview(BigDecimal price, Plan.Schedule schedule) {}

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject PlanRepository plans;
    @Inject TenderRepository tenders;
    @Inject BidRanking ranking;
    @Inject DependencyPlanner planner;

    @Transactional
    @WorkflowAudit
    public Opened createTender(String actor, long project, Create command) {
        access.requireActor(actor, "ADMIN");
        Inputs.require(command);
        var current = repairs.lockProject(project, RepairRepository.Lock.WRITE);
        if (!current.inProgress()) {
            throw new WorkflowException(CONFLICT, "Сначала утвердите план проекта");
        }
        var deadline = Inputs.require(command.deadline());
        if (!deadline.isAfter(Instant.now())) {
            throw new WorkflowException(
                    INVALID_INPUT, "Срок приёма предложений должен быть в будущем");
        }
        var workIds = Inputs.ids(command.workIds());
        var graph = PlanDataMapper.toPlan(plans.loadGraph(project, current.currentVersion()));
        var planned =
                graph.works().stream()
                        .filter(work -> work.status().equals("PLANNED"))
                        .map(Plan.Work::id)
                        .collect(java.util.stream.Collectors.toSet());
        if (!planned.containsAll(workIds) || workIds.stream().anyMatch(tenders::alreadyOpen)) {
            throw new WorkflowException(
                    CONFLICT, "В лот входят только свободные работы текущей версии");
        }
        return open(
                project,
                current.currentVersion(),
                Inputs.text(command.name(), 200),
                deadline,
                workIds);
    }

    @Transactional
    @WorkflowAudit
    public int inviteEligibleContractors(String actor, long tenderId) {
        access.requireActor(actor, "ADMIN");
        var tender = activeTender(tenderId);
        requireOpen(tender);
        return tenders.inviteEligible(tenderId);
    }

    @Transactional
    public List<TenderInvitation> invitations(String actor) {
        return tenders.invitations(contractor(actor)).stream()
                .map(
                        row ->
                                new TenderInvitation(
                                        row.tenderId(),
                                        row.name(),
                                        row.deadline(),
                                        row.status(),
                                        row.reason()))
                .toList();
    }

    @Transactional
    @WorkflowAudit
    public void respond(String actor, long tenderId, InvitationResponse command) {
        long contractor = contractor(actor);
        requireOpen(activeTender(tenderId));
        boolean accepted = Inputs.require(Inputs.require(command).accepted());
        tenders.respond(
                tenderId,
                contractor,
                accepted ? "ACCEPTED" : "DECLINED",
                accepted ? null : Inputs.text(command.reason(), 2000));
    }

    @Transactional
    @WorkflowAudit
    public long submitBid(String actor, long tenderId, Offer command) {
        long contractor = contractor(actor);
        requireOpen(activeTender(tenderId));
        if (!tenders.acceptedInvitation(tenderId, contractor)
                || !tenders.stillEligible(tenderId, contractor)) {
            throw new WorkflowException(
                    CONFLICT, "Нужно принять приглашение и соответствовать условиям лота");
        }
        Inputs.require(command);
        int warranty = Inputs.require(command.warrantyMonths());
        if (warranty < 0 || warranty > 600) {
            throw new WorkflowException(INVALID_INPUT, "Недопустимый срок гарантии");
        }
        return tenders.appendBid(
                tenderId,
                contractor,
                Inputs.positive(command.price(), 14, 2),
                Inputs.days(command.durationDays()),
                Inputs.require(command.startDate()),
                warranty);
    }

    @Transactional
    @WorkflowAudit
    public Ranking rankBids(String actor, long tenderId, Map<String, BigDecimal> weights) {
        long admin = access.requireActor(actor, "ADMIN");
        var tender = activeTender(tenderId);
        if (tender.accepting() || !Set.of("OPEN", "UNDER_REVIEW").contains(tender.status())) {
            throw new WorkflowException(
                    CONFLICT, "Рейтинг доступен после окончания приёма предложений");
        }
        var criteria = weights(weights);
        var offers =
                tenders.latestOffers(tenderId).stream()
                        .filter(offer -> tenders.stillEligible(tenderId, offer.contractorId()))
                        .map(RankingDataMapper::input)
                        .toList();
        if (offers.isEmpty()) {
            throw new WorkflowException(CONFLICT, "В тендере нет допустимых предложений");
        }
        var result = ranking.rank(offers, criteria);
        long run =
                tenders.saveRanking(
                        tenderId,
                        admin,
                        RankingDataMapper.weights(criteria),
                        result.stream().map(RankingDataMapper::result).toList());
        if (tender.status().equals("OPEN")) {
            tenders.status(tenderId, "OPEN", "UNDER_REVIEW");
        }
        return new Ranking(run, result);
    }

    @Transactional
    public AwardPreview previewAward(String actor, long tenderId, long bidId) {
        access.requireActor(actor, "ADMIN");
        var tender = activeTender(tenderId);
        var bid = rankedBid(tender, bidId);
        var ids = tenders.workIds(tenderId);
        Map<Long, LocalDate> earliest = tenders.awardedStarts(tender.projectId(), tender.version());
        Map<Long, Integer> durations = new HashMap<>();
        ids.forEach(
                id -> {
                    earliest.put(id, bid.startDate());
                    durations.put(id, bid.durationDays());
                });
        return new AwardPreview(
                bid.price(),
                planner.schedule(
                        PlanDataMapper.toPlan(
                                plans.loadGraph(tender.projectId(), tender.version())),
                        LocalDate.now(),
                        earliest,
                        durations));
    }

    @Transactional
    @WorkflowAudit
    public AwardPreview selectWinner(
            String actor, long tenderId, long bidId, String justification) {
        access.requireActor(actor, "ADMIN");
        var tender = activeTender(tenderId);
        var bid = rankedBid(tender, bidId);
        String reason =
                bid.rank() == 1 && (justification == null || justification.isBlank())
                        ? null
                        : Inputs.text(justification, 4000);
        if (!tenders.stillEligible(tenderId, bid.contractorId())) {
            throw new WorkflowException(
                    CONFLICT, "Подрядчик больше не соответствует требованиям лота");
        }
        for (long work : tenders.workIds(tenderId)) {
            plans.assign(work, bid.contractorId(), bid.durationDays());
        }
        tenders.recordWinner(tenderId, bidId, reason);
        var schedule =
                planner.schedule(
                        PlanDataMapper.toPlan(
                                plans.loadGraph(tender.projectId(), tender.version())),
                        LocalDate.now(),
                        tenders.awardedStarts(tender.projectId(), tender.version()),
                        Map.of());
        plans.saveSchedule(PlanDataMapper.scheduleRows(schedule));
        return new AwardPreview(bid.price(), schedule);
    }

    @Transactional
    @WorkflowAudit
    public void cancelTender(String actor, long tenderId) {
        access.requireActor(actor, "ADMIN");
        var tender = activeTender(tenderId);
        if (!Set.of("DRAFT", "OPEN", "UNDER_REVIEW").contains(tender.status())) {
            throw new WorkflowException(
                    CONFLICT, "Отменить можно лот, по которому исполнитель ещё не назначен");
        }
        tenders.status(tenderId, tender.status(), "CANCELLED");
    }

    @Transactional
    @WorkflowAudit
    public Opened refuseAward(String actor, long tenderId) {
        long contractor = contractor(actor);
        var tender = activeTender(tenderId);
        if (!tender.status().equals("CLOSED") || !tenders.isWinner(tenderId, contractor)) {
            throw new WorkflowException(
                    CONFLICT, "Отказаться от назначения может победитель закрытого лота");
        }
        var works = tenders.workIds(tenderId);
        for (long work : works) {
            plans.unassign(work, contractor);
        }
        tenders.status(tenderId, "CLOSED", "CANCELLED");
        return open(
                tender.projectId(),
                tender.version(),
                tender.name(),
                Instant.now().plus(7, ChronoUnit.DAYS),
                works);
    }

    public List<Long> reissueTenders(
            long projectId, int oldVersion, int newVersion, Map<Long, Long> idMap) {
        var opened = new java.util.ArrayList<Long>();
        for (long oldId : tenders.unclosedTenders(projectId, oldVersion)) {
            var old = tenders.load(oldId);
            var ids =
                    tenders.workIds(oldId).stream()
                            .map(idMap::get)
                            .filter(java.util.Objects::nonNull)
                            .toList();
            tenders.status(oldId, old.status(), "CANCELLED");
            if (!ids.isEmpty()) {
                var deadline =
                        old.deadline().isAfter(Instant.now())
                                ? old.deadline()
                                : Instant.now().plus(7, ChronoUnit.DAYS);
                opened.add(open(projectId, newVersion, old.name(), deadline, ids).tenderId());
            }
        }
        return opened;
    }

    public Opened open(
            long projectId, int version, String name, Instant deadline, Iterable<Long> works) {
        long tender = tenders.insert(projectId, version, name, deadline);
        works.forEach(work -> tenders.addWork(tender, work));
        return new Opened(tender, tenders.inviteEligible(tender));
    }

    private TenderRepository.Tender activeTender(long id) {
        long projectId = tenders.projectOf(id);
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        var tender = tenders.load(id);
        if (!project.inProgress() || tender.version() != project.currentVersion()) {
            throw new WorkflowException(CONFLICT, "Лот относится к неактуальному плану");
        }
        return tender;
    }

    private TenderRepository.Bid rankedBid(TenderRepository.Tender tender, long bidId) {
        var bid = tenders.bid(tender.id(), bidId);
        if (!tender.status().equals("UNDER_REVIEW") || bid.rank() == null) {
            throw new WorkflowException(
                    CONFLICT, "Предложение должно участвовать в действующем рейтинге");
        }
        return bid;
    }

    private void requireOpen(TenderRepository.Tender tender) {
        if (!tender.status().equals("OPEN") || !tender.accepting()) {
            throw new WorkflowException(CONFLICT, "Приём предложений завершён");
        }
    }

    private long contractor(String actor) {
        return access.requireContractor(access.requireActor(actor, "CONTRACTOR"));
    }

    private Map<BidRanking.Criterion, BigDecimal> weights(Map<String, BigDecimal> request) {
        if (request == null || request.isEmpty()) {
            return Map.of(
                    BidRanking.Criterion.PRICE,
                    BigDecimal.valueOf(40),
                    BidRanking.Criterion.DURATION,
                    BigDecimal.valueOf(25),
                    BidRanking.Criterion.LATE,
                    BigDecimal.valueOf(15),
                    BidRanking.Criterion.REWORK,
                    BigDecimal.valueOf(15),
                    BidRanking.Criterion.WARRANTY,
                    BigDecimal.valueOf(5));
        }
        var result = new EnumMap<BidRanking.Criterion, BigDecimal>(BidRanking.Criterion.class);
        try {
            request.forEach(
                    (key, value) ->
                            result.put(
                                    BidRanking.Criterion.valueOf(key),
                                    Inputs.positive(value, 9, 4)));
        } catch (IllegalArgumentException failure) {
            throw new WorkflowException(INVALID_INPUT, "Неизвестный критерий рейтинга");
        }
        return result;
    }
}
