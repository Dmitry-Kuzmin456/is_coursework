package ru.remkomstroy.service.support;

import ru.remkomstroy.repository.interfaces.WorkJournalRepository;
import ru.remkomstroy.service.interfaces.WorkJournalService;

public final class JournalDataMapper {
    private JournalDataMapper() {}

    public static WorkJournalService.JournalEntry entry(WorkJournalRepository.EntryRow row) {
        return new WorkJournalService.JournalEntry(
                row.id(), row.performedOn(), row.description(), row.volume(), row.materials());
    }

    public static WorkJournalService.Evidence evidence(WorkJournalRepository.EvidenceRow row) {
        return new WorkJournalService.Evidence(
                row.id(), row.kind(), row.fileName(), row.mediaType());
    }
}
