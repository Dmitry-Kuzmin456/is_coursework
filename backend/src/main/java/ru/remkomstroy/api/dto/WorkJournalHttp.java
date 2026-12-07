package ru.remkomstroy.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class WorkJournalHttp {
    private WorkJournalHttp() {}

    public record EntryRequest(
            LocalDate performedOn,
            String description,
            BigDecimal completedVolume,
            String materials) {}

    public record UploadRequest(String kind, String fileName, String mediaType, String base64) {}

    public record JournalResponse(
            List<WorkJournalHttp.EntryResponse> entries,
            List<WorkJournalHttp.EvidenceResponse> evidence) {}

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
