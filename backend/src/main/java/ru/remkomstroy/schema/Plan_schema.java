package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class Plan_schema {
    private Plan_schema() {}

    public record Graph(List<Plan_schema.Work> works, List<Plan_schema.Edge> dependencies) {}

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
            List<Plan_schema.Slot> slots, List<String> criticalPath, LocalDate finishExclusive) {}
}
