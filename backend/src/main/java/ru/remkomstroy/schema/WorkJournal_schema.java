package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class WorkJournal_schema {
    private WorkJournal_schema() {}

    public record EntryRequest(
            LocalDate performedOn,
            String description,
            BigDecimal completedVolume,
            String materials) {}

    public record UploadRequest(String kind, String fileName, String mediaType, String base64) {}

    public record JournalResponse(
            List<WorkJournal_schema.EntryResponse> entries,
            List<WorkJournal_schema.EvidenceResponse> evidence) {}

    public record EntryResponse(
            long id,
            LocalDate performedOn,
            String description,
            BigDecimal volume,
            String materials) {}

    public record EvidenceResponse(long id, String kind, String fileName, String mediaType) {}

    public record EntryCreatedResponse(long entryId) {}

    public record EvidenceCreatedResponse(long evidenceId) {}
}
