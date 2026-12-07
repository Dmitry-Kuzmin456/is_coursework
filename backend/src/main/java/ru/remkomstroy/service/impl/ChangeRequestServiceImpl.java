package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.FORBIDDEN;
import static ru.remkomstroy.service.support.WorkflowException.Kind.INVALID_INPUT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.repository.interfaces.ChangeRequestRepository;
import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.repository.interfaces.TenderRepository;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.interfaces.ChangeRequestService;
import ru.remkomstroy.service.interfaces.TenderService;
import ru.remkomstroy.service.model.ChangeRequestView;
import ru.remkomstroy.service.model.Plan;
import ru.remkomstroy.service.support.DependencyPlanner;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.PlanDataMapper;
import ru.remkomstroy.service.support.PlanVersionFactory;
import ru.remkomstroy.service.support.WorkflowAudit;
import ru.remkomstroy.service.support.WorkflowException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class ChangeRequestServiceImpl implements ChangeRequestService {

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject PlanRepository plans;
    @Inject ChangeRequestRepository changes;
    @Inject PlanVersionFactory factory;
    @Inject DependencyPlanner planner;
    @Inject TenderService tenders;
    @Inject TenderRepository tenderRepository;

    @Transactional
    @WorkflowAudit
    @Override
    public long reportDefect(String login, long projectId, String code, Defect defect) {
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        var work = repairs.findCurrentWork(projectId, project.currentVersion(), code);
        long author = access.requireWorkOwner(login, work);
        if (!project.inProgress() || !Set.of("IN_PROGRESS", "REWORK").contains(work.status())) {
            throw new WorkflowException(CONFLICT, "О дефекте сообщает исполнитель активной работы");
        }
        Inputs.require(defect);
        long element = Inputs.id(defect.elementId());
        if (plans.facilityOf(project.elementId()) != plans.facilityOf(element)) {
            throw new WorkflowException(
                    INVALID_INPUT, "Элемент дефекта должен относиться к объекту проекта");
        }
        long id =
                changes.insert(
                        work.id(),
                        element,
                        author,
                        Inputs.text(defect.description(), 5000),
                        Inputs.positive(defect.volume(), 14, 3),
                        Boolean.TRUE.equals(defect.blocksWork()));
        for (long evidence : Inputs.ids(defect.photoIds())) {
            changes.attach(id, work.id(), evidence);
        }
        return id;
    }

    @Transactional
    @Override
    public List<ChangeRequestView> list(String login, long project) {
        access.requireProjectViewer(login, project);
        return changes.list(project).stream()
                .map(
                        row ->
                                new ChangeRequestView(
                                        row.id(),
                                        row.projectId(),
                                        row.sourceWorkId(),
                                        row.workCode(),
                                        row.elementId(),
                                        row.authorId(),
                                        row.description(),
                                        row.status(),
                                        row.explanation(),
                                        row.proposedVolume(),
                                        row.blocksSourceWork(),
                                        row.expertId()))
                .toList();
    }

    @Transactional
    @WorkflowAudit
    @Override
    public void review(String login, long id, Decision command) {
        long expert = access.requireActor(login, "EXPERT");
        lockActiveProject(id);
        Inputs.require(command);
        String decision = Inputs.text(command.decision(), 30);
        if (!Set.of("APPROVED", "REJECTED", "NEEDS_CLARIFICATION").contains(decision)) {
            throw new WorkflowException(INVALID_INPUT, "Неизвестное решение эксперта");
        }
        changes.review(id, expert, decision, Inputs.text(command.explanation(), 5000));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public void resubmit(String login, long id, Defect clarification) {
        long actor = access.requireActor(login, "CONTRACTOR");
        lockActiveProject(id);
        var request = changes.find(id);
        if (request.authorId() != actor) {
            throw new WorkflowException(FORBIDDEN, "Уточнить запрос может его автор");
        }
        Inputs.require(clarification);
        changes.resubmit(
                id,
                Inputs.text(clarification.description(), 5000),
                Inputs.positive(clarification.volume(), 14, 3),
                Boolean.TRUE.equals(clarification.blocksWork()));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public Published publishChange(String login, long id, Publish command) {
        long admin = access.requireActor(login, "ADMIN");
        var project = lockActiveProject(id);
        var request = changes.find(id);
        if (!request.status().equals("APPROVED") || request.expertId() == null) {
            throw new WorkflowException(CONFLICT, "Эксперт должен одобрить запрос");
        }
        Inputs.require(command);
        int oldVersion = project.currentVersion();
        long projectId = request.projectId();
        var original = repairs.findCurrentWork(projectId, oldVersion, request.workCode());
        if (request.blocksSourceWork()
                && Set.of("ACCEPTED", "CANCELLED").contains(original.status())) {
            throw new WorkflowException(
                    CONFLICT, "Завершённую исходную работу нельзя заблокировать");
        }
        long type = Inputs.id(command.workTypeId());
        plans.workType(type);
        Long candidate = original.contractorId();
        Long contractor = candidate != null && plans.canPerform(candidate, type) ? candidate : null;
        BigDecimal volume = command.volume() == null ? request.proposedVolume() : command.volume();
        var addition =
                new Plan.Work(
                        0,
                        "CHANGE-" + id,
                        Inputs.text(command.name(), 200),
                        type,
                        request.elementId(),
                        Inputs.positive(volume, 14, 3),
                        Inputs.days(command.estimatedDays()),
                        contractor == null ? "PLANNED" : "ASSIGNED",
                        contractor);
        var oldGraph = PlanDataMapper.toPlan(plans.loadGraph(projectId, oldVersion));
        int newVersion = oldVersion + 1;
        var copy =
                factory.copy(
                        projectId,
                        newVersion,
                        oldGraph,
                        original.id(),
                        addition,
                        request.blocksSourceWork());
        var schedule =
                planner.schedule(
                        PlanDataMapper.toPlan(plans.loadGraph(projectId, newVersion)),
                        LocalDate.now(),
                        tenderRepository.awardedStarts(projectId, newVersion),
                        Map.of());
        plans.saveSchedule(PlanDataMapper.scheduleRows(schedule));
        plans.confirm(projectId, newVersion, request.expertId());
        plans.approve(projectId, newVersion, admin);
        // Обновление запускает триггер второго этапа и повышает current_version.
        changes.done(id);
        List<Long> opened =
                new ArrayList<>(
                        tenders.reissueTenders(
                                projectId, oldVersion, newVersion, copy.migratedIds()));
        if (contractor == null) {
            Instant deadline =
                    command.tenderDeadline() == null
                            ? Instant.now().plus(7, ChronoUnit.DAYS)
                            : command.tenderDeadline();
            if (!deadline.isAfter(Instant.now())) {
                throw new WorkflowException(INVALID_INPUT, "Срок нового тендера уже истёк");
            }
            opened.add(
                    tenders.open(
                                    projectId,
                                    newVersion,
                                    addition.name(),
                                    deadline,
                                    List.of(copy.addedWorkId()))
                            .tenderId());
        }
        return new Published(
                newVersion, copy.addedWorkId(), contractor, List.copyOf(opened), schedule);
    }

    private RepairRepository.Project lockActiveProject(long request) {
        var project =
                repairs.lockProject(changes.find(request).projectId(), RepairRepository.Lock.WRITE);
        if (!project.inProgress()) {
            throw new WorkflowException(CONFLICT, "Проект не находится в работе");
        }
        return project;
    }
}
