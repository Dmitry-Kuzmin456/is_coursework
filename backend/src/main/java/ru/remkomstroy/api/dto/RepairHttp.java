package ru.remkomstroy.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class RepairHttp {
    private RepairHttp() {}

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
            long projectId, int version, PlanHttp.Graph graph, PlanHttp.Schedule schedule) {}

    public record ReadyWorkResponse(long id, String workCode, String name, int versionNo) {}
}
