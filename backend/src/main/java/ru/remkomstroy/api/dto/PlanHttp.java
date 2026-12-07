package ru.remkomstroy.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PlanHttp {
    private PlanHttp() {}

    public record Graph(List<PlanHttp.Work> works, List<PlanHttp.Edge> dependencies) {}

    public record Work(
            long id,
            String code,
            String name,
            long typeId,
            long elementId,
            BigDecimal volume,
            int estimatedDays,
            String status,
            Long contractorId) {}

    public record Edge(long before, long after) {}

    public record Slot(long workId, String workCode, LocalDate start, LocalDate endExclusive) {}

    public record Schedule(
            List<PlanHttp.Slot> slots, List<String> criticalPath, LocalDate finishExclusive) {}
}
