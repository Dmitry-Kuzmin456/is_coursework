package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.repository.interfaces.MonitoringRepository;
import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.repository.interfaces.TenderRepository;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.interfaces.MonitoringService;
import ru.remkomstroy.service.support.BidRanking;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.WorkflowAudit;
import ru.remkomstroy.service.support.WorkflowException;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class MonitoringServiceImpl implements MonitoringService {

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject MonitoringRepository monitoring;
    @Inject TenderRepository tenders;

    @Transactional
    @Override
    public void scanDelays() {
        monitoring.scanDelays();
    }

    @Transactional
    @Override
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
    @Override
    public void markRead(String login, long alert) {
        monitoring.markRead(access.requireActor(login, "ADMIN"), alert);
    }

    @Transactional
    @Override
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
    @Override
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
    @Override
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
