package ru.remkomstroy.repository.interfaces;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface WorkJournalRepository {

    record EntryRow(
            long id,
            LocalDate performedOn,
            String description,
            BigDecimal volume,
            String materials) {}

    record EvidenceRow(long id, String kind, String fileName, String mediaType) {}

    long append(
            long work,
            long actor,
            LocalDate date,
            String description,
            BigDecimal volume,
            String materials);

    long upload(
            long work,
            long actor,
            String kind,
            String fileName,
            String contentType,
            byte[] contents);

    List<EntryRow> entries(long project, String code, int version);

    List<EvidenceRow> evidence(long work);

    byte[] evidenceContents(long work, long evidenceId);

    long submit(long work, long actor, Set<Long> evidence);
}
