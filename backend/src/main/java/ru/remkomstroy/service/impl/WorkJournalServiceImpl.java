package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.INVALID_INPUT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.repository.interfaces.WorkJournalRepository;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.interfaces.WorkJournalService;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.JournalDataMapper;
import ru.remkomstroy.service.support.WorkflowAudit;
import ru.remkomstroy.service.support.WorkflowException;

import java.math.BigDecimal;
import java.util.Set;

@ApplicationScoped
public class WorkJournalServiceImpl implements WorkJournalService {

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject PlanRepository plans;
    @Inject WorkJournalRepository journal;

    @Transactional
    @WorkflowAudit
    @Override
    public long append(String login, long project, String code, Entry command) {
        var work = activeWork(project, code);
        long actor = access.requireWorkOwner(login, work);
        Inputs.require(command);
        BigDecimal volume = command.completedVolume();
        if (volume != null && volume.signum() != 0) {
            Inputs.positive(volume, 14, 3);
        }
        return journal.append(
                work.id(),
                actor,
                Inputs.require(command.performedOn()),
                Inputs.text(command.description(), 5000),
                volume,
                command.materials() == null ? null : Inputs.text(command.materials(), 5000));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public long upload(String login, long project, String code, Upload command) {
        var work = activeWork(project, code);
        long actor = access.requireWorkOwner(login, work);
        Inputs.require(command);
        String kind = Inputs.text(command.kind(), 20);
        if (!Set.of("PHOTO", "ACT", "TEST_REPORT").contains(kind)) {
            throw new WorkflowException(INVALID_INPUT, "Неизвестный вид вложения");
        }
        byte[] content = Inputs.require(command.content());
        if (content.length == 0 || content.length > 20_971_520) {
            throw new WorkflowException(
                    INVALID_INPUT, "Размер вложения должен быть от 1 байта до 20 МиБ");
        }
        return journal.upload(
                work.id(),
                actor,
                kind,
                Inputs.text(command.fileName(), 255),
                Inputs.text(command.mediaType(), 100),
                content);
    }

    @Transactional
    @Override
    public Journal view(String login, long project, String code) {
        var current = repairs.lockProject(project, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, project);
        var work = repairs.findCurrentWork(project, current.currentVersion(), code);
        return new Journal(
                journal.entries(project, code, current.currentVersion()).stream()
                        .map(JournalDataMapper::entry)
                        .toList(),
                journal.evidence(work.id()).stream().map(JournalDataMapper::evidence).toList());
    }

    @Transactional
    @Override
    public byte[] download(
            String login, long project, String code, long evidenceId, Integer version) {
        var current = repairs.lockProject(project, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, project);
        var work =
                repairs.findCurrentWork(
                        project, version == null ? current.currentVersion() : version, code);
        byte[] content = journal.evidenceContents(work.id(), evidenceId);
        if (content == null) {
            throw new WorkflowException(NOT_FOUND, "Вложение не найдено");
        }
        return content;
    }

    private RepairRepository.Work activeWork(long project, String code) {
        var current = repairs.lockProject(project, RepairRepository.Lock.WRITE);
        var work = repairs.findCurrentWork(project, current.currentVersion(), code);
        if (!current.inProgress() || !Set.of("IN_PROGRESS", "REWORK").contains(work.status())) {
            throw new WorkflowException(
                    CONFLICT, "Работа должна выполняться или находиться на доработке");
        }
        return work;
    }
}
