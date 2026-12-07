package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ChangeRequest_schema {
    private ChangeRequest_schema() {}

    public record DefectRequest(
            String description,
            Long elementId,
            BigDecimal volume,
            Boolean blocksWork,
            List<Long> photoIds) {}

    public record DecisionRequest(String decision, String explanation) {}

    public record PublishRequest(
            Long workTypeId,
            String name,
            Integer estimatedDays,
            BigDecimal volume,
            Instant tenderDeadline) {}

    public record PublishedResponse(
            int version,
            long addedWorkId,
            Long contractorId,
            List<Long> openedTenders,
            Plan_schema.Schedule schedule) {}

    public record ChangeResponse(
            long id,
            long projectId,
            long sourceWorkId,
            String workCode,
            long elementId,
            long authorId,
            String description,
            String status,
            String explanation,
            BigDecimal proposedVolume,
            boolean blocksSourceWork,
            Long expertId) {}

    public record ReportedResponse(long requestId) {}
}
