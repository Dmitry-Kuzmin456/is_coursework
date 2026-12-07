package ru.remkomstroy.schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class Monitoring_schema {
    private Monitoring_schema() {}

    public record AlertResponse(
            long id, long workId, String workCode, Instant plannedEnd, Instant createdAt) {}

    public record StatusResponse(
            String status, int version, List<Monitoring_schema.ExecutionResponse> works) {}

    public record ExecutionResponse(
            long workId,
            String workCode,
            String status,
            Instant plannedStart,
            Instant plannedEnd,
            Instant startedAt,
            Instant finishedAt) {}

    public record CompletionResponse(
            List<Monitoring_schema.WarrantyResponse> warranties,
            Map<Long, Bid_schema.History> contractorHistory) {}

    public record WarrantyResponse(
            long workId,
            String workCode,
            Long contractorId,
            LocalDate acceptedOn,
            LocalDate warrantyUntil,
            boolean late) {}

    public record Claim(String description) {}

    public record ClaimResponse(long claimId) {}
}
