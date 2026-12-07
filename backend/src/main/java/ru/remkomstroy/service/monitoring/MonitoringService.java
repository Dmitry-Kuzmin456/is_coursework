package ru.remkomstroy.service.monitoring;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.MonitoringRepository;
import ru.remkomstroy.repo.RepairRepository;
import ru.remkomstroy.repo.TenderRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.tender.BidRanking;
import ru.remkomstroy.service.validation.Inputs;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class MonitoringService {

    public record Alert(
            long id, long workId, String workCode, Instant plannedEnd, Instant createdAt) {}

    public record Warranty(
            long workId,
            String workCode,
            Long contractorId,
            LocalDate acceptedOn,
            LocalDate warrantyUntil,
            boolean late) {}

    public record Execution(
            long workId,
            String workCode,
            String status,
            Instant plannedStart,
            Instant plannedEnd,
            Instant startedAt,
            Instant finishedAt) {}

    public record ProjectStatus(String status, int version, List<Execution> works) {}

    public record Completion(
            List<Warranty> warranties, Map<Long, BidRanking.History> contractorHistory) {}

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject MonitoringRepository monitoring;
    @Inject TenderRepository tenders;

    @Transactional
    public void scanDelays() {
        monitoring.scanDelays();
    }

    @Transactional
    public List<Alert> alerts(String login) {
        return monitoring.alerts(access.requireActor(login, "ADMIN")).stream()
                .map(
                        row ->
                                new Alert(
                                        row.id(),
                                        row.workId(),
                                        row.workCode(),
                                        row.plannedEnd(),
                                        row.createdAt()))
                .toList();
    }

    @Transactional
    public void markRead(String login, long alert) {
        monitoring.markRead(access.requireActor(login, "ADMIN"), alert);
    }

    @Transactional
    public ProjectStatus status(String login, long project) {
        var current = repairs.lockProject(project, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, project);
        return new ProjectStatus(
                current.status(),
                current.currentVersion(),
                monitoring.execution(project, current.currentVersion()).stream()
                        .map(
                                row ->
                                        new Execution(
                                                row.workId(),
                                                row.workCode(),
                                                row.status(),
                                                row.plannedStart(),
                                                row.plannedEnd(),
                                                row.startedAt(),
                                                row.finishedAt()))
                        .toList());
    }

    @Transactional
    public Completion completion(String login, long project) {
        var current = repairs.lockProject(project, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, project);
        requireCompleted(current.status());
        var warranties =
                monitoring.warranties(project, current.currentVersion()).stream()
                        .map(
                                row ->
                                        new Warranty(
                                                row.workId(),
                                                row.workCode(),
                                                row.contractorId(),
                                                row.acceptedOn(),
                                                row.warrantyUntil(),
                                                row.late()))
                        .toList();
        Map<Long, BidRanking.History> history = new LinkedHashMap<>();
        warranties.stream()
                .map(Warranty::contractorId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .forEach(
                        id -> {
                            var row = tenders.history(id);
                            history.put(
                                    id,
                                    new BidRanking.History(
                                            row.late(), row.reworks(), row.warrantyClaims()));
                        });
        return new Completion(warranties, history);
    }

    @Transactional
    @WorkflowAudit
    public long fileClaim(String login, long project, String code, String description) {
        long admin = access.requireActor(login, "ADMIN");
        var current = repairs.lockProject(project, RepairRepository.Lock.WRITE);
        requireCompleted(current.status());
        var covered =
                monitoring.warranties(project, current.currentVersion()).stream()
                        .filter(
                                warranty ->
                                        warranty.workCode().equals(code)
                                                && warranty.warrantyUntil() != null
                                                && !warranty.warrantyUntil()
                                                        .isBefore(LocalDate.now()))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new WorkflowException(
                                                CONFLICT, "У работы нет действующей гарантии"));
        return monitoring.claim(admin, covered.workId(), Inputs.text(description, 5000));
    }

    private void requireCompleted(String status) {
        if (!status.equals("COMPLETED")) {
            throw new WorkflowException(CONFLICT, "Проект ещё не закрыт");
        }
    }
}
