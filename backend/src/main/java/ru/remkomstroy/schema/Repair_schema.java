package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class Repair_schema {
    private Repair_schema() {}

    public record CreateProjectRequest(
            String name,
            String defect,
            String priority,
            Long elementId,
            Long workTypeId,
            BigDecimal volume,
            Integer estimatedDays,
            LocalDate requestedFinishOn) {}

    public record ProjectPlanResponse(
            long projectId, int version, Plan_schema.Graph graph, Plan_schema.Schedule schedule) {}

    public record ReadyWorkResponse(long id, String workCode, String name, int versionNo) {}
}
