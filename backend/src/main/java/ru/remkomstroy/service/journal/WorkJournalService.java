package ru.remkomstroy.service.journal;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;
import static ru.remkomstroy.model.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.PlanRepository;
import ru.remkomstroy.repo.RepairRepository;
import ru.remkomstroy.repo.WorkJournalRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.validation.Inputs;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class WorkJournalService {

    public record Entry(
            LocalDate performedOn,
            String description,
            BigDecimal completedVolume,
            String materials) {}

    public record Upload(String kind, String fileName, String mediaType, byte[] content) {}

    public record JournalEntry(
            long id,
            LocalDate performedOn,
            String description,
            BigDecimal volume,
            String materials) {}

    public record Evidence(long id, String kind, String fileName, String mediaType) {}

    public record Journal(List<JournalEntry> entries, List<Evidence> evidence) {}

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject PlanRepository plans;
    @Inject WorkJournalRepository journal;

    @Transactional
    @WorkflowAudit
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
