package ru.remkomstroy.service.acceptance;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.PlanRepository;
import ru.remkomstroy.repo.RepairRepository;
import ru.remkomstroy.repo.Stage2Repository;
import ru.remkomstroy.repo.WorkJournalRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.journal.JournalDataMapper;
import ru.remkomstroy.service.plan.PlanDataMapper;
import ru.remkomstroy.service.validation.Inputs;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class AcceptanceService {

    public sealed interface AcceptanceCommand {
        Target target();

        record Target(String login, long projectId, String workCode) {}

        record Accept(Target target) implements AcceptanceCommand {}

        record Rework(Target target, String remarks, LocalDate deadline)
                implements AcceptanceCommand {}

        record Submit(Target target, List<Long> evidenceIds) implements AcceptanceCommand {}
    }

    public record AcceptanceSummary(
            long projectId,
            int versionNo,
            long acceptedCount,
            long remainingCount,
            boolean readyToClose,
            List<Long> unlockedWorks) {}

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject Stage2Repository acceptance;

    @Inject PlanRepository plans;
    @Inject WorkJournalRepository journal;
    @Inject AcceptancePolicy policy;

    @Transactional
    @WorkflowAudit
    public long submitForAcceptance(AcceptanceCommand.Submit command) {
        var target = command.target();
        long projectId = target.projectId();
        String workCode = target.workCode();
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        var work = repairs.findCurrentWork(projectId, project.currentVersion(), workCode);
        long actor = access.requireWorkOwner(target.login(), work);
        if (!project.inProgress() || !Set.of("IN_PROGRESS", "REWORK").contains(work.status())) {
            throw new WorkflowException(
                    CONFLICT, "Работу нельзя передать на приёмку в текущем статусе");
        }
        requireUnblocked(projectId, project.currentVersion(), work.id());
        var selected = Inputs.ids(command.evidenceIds());
        policy.checkSubmission(
                work.volume(),
                journal.entries(projectId, workCode, project.currentVersion()).stream()
                        .map(JournalDataMapper::entry)
                        .toList(),
                journal.evidence(work.id()).stream().map(JournalDataMapper::evidence).toList(),
                selected);
        long id = journal.submit(work.id(), actor, selected);
        plans.workStatus(work.id(), work.status(), "ON_ACCEPTANCE");
        plans.finish(work.id());
        return id;
    }

    @Transactional
    @WorkflowAudit
    public void closeProject(String login, long projectId) {
        access.requireActor(login, "ADMIN");
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        if (!project.inProgress()) {
            throw new WorkflowException(CONFLICT, "Проект не находится в работе");
        }
        policy.checkClosure(
                PlanDataMapper.toPlan(plans.loadGraph(projectId, project.currentVersion())));
        plans.projectStatus(projectId, "IN_PROGRESS", "COMPLETED");
    }

    @Transactional
    @WorkflowAudit
    public AcceptanceSummary acceptWork(AcceptanceCommand.Accept command) {
        var target = command.target();
        long projectId = target.projectId();
        long expertId = access.requireActor(target.login(), "EXPERT");
        long workId = requireWorkAwaitingAcceptance(projectId, target.workCode());
        var result = acceptance.acceptWork(new Stage2Repository.AcceptanceTarget(workId, expertId));
        var blocked = plans.blockedWorks(projectId, result.versionNo());
        return new AcceptanceSummary(
                result.projectId(),
                result.versionNo(),
                result.acceptedCount(),
                result.remainingCount(),
                result.readyToClose(),
                result.unlockedWorkIds().stream().filter(id -> !blocked.contains(id)).toList());
    }

    @Transactional
    @WorkflowAudit
    public void returnForRework(AcceptanceCommand.Rework command) {
        var target = command.target();
        long expertId = access.requireActor(target.login(), "EXPERT");
        if (command.remarks() == null
                || command.remarks().isBlank()
                || command.deadline() == null) {
            throw new WorkflowException(INVALID_INPUT, "Укажите замечания и срок исправления");
        }
        long workId = requireWorkAwaitingAcceptance(target.projectId(), target.workCode());
        acceptance.registerRework(
                new Stage2Repository.ReworkDecision(
                        new Stage2Repository.AcceptanceTarget(workId, expertId),
                        command.remarks(),
                        command.deadline()));
        plans.reopen(workId);
    }

    private long requireWorkAwaitingAcceptance(long projectId, String workCode) {
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        if (!project.inProgress()) {
            throw new WorkflowException(CONFLICT, "Проект не находится в работе");
        }
        var work = repairs.findCurrentWork(projectId, project.currentVersion(), workCode);
        if (!work.awaitingAcceptance()) {
            throw new WorkflowException(CONFLICT, "Работа не ожидает приёмки");
        }
        requireUnblocked(projectId, project.currentVersion(), work.id());
        return work.id();
    }

    private void requireUnblocked(long project, int version, long work) {
        if (plans.blockedWorks(project, version).contains(work)
                || !plans.predecessorsAccepted(work)) {
            throw new WorkflowException(
                    CONFLICT, "Работа заблокирована зависимостью или запросом на изменение");
        }
    }
}
