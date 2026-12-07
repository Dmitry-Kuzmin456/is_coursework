package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.INVALID_INPUT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.repository.interfaces.AcceptanceRepository;
import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.repository.interfaces.WorkJournalRepository;
import ru.remkomstroy.service.interfaces.AcceptanceService;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.model.AcceptanceCommand;
import ru.remkomstroy.service.model.AcceptanceSummary;
import ru.remkomstroy.service.support.AcceptancePolicy;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.JournalDataMapper;
import ru.remkomstroy.service.support.PlanDataMapper;
import ru.remkomstroy.service.support.WorkflowAudit;
import ru.remkomstroy.service.support.WorkflowException;

import java.util.Set;

@ApplicationScoped
public class AcceptanceServiceImpl implements AcceptanceService {
    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject AcceptanceRepository acceptance;

    @Inject PlanRepository plans;
    @Inject WorkJournalRepository journal;
    @Inject AcceptancePolicy policy;

    @Transactional
    @WorkflowAudit
    @Override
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
    @Override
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
    @Override
    public AcceptanceSummary acceptWork(AcceptanceCommand.Accept command) {
        var target = command.target();
        long projectId = target.projectId();
        long expertId = access.requireActor(target.login(), "EXPERT");
        long workId = requireWorkAwaitingAcceptance(projectId, target.workCode());
        var result =
                acceptance.acceptWork(new AcceptanceRepository.AcceptanceTarget(workId, expertId));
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
    @Override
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
                new AcceptanceRepository.ReworkDecision(
                        new AcceptanceRepository.AcceptanceTarget(workId, expertId),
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
