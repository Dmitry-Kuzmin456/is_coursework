package ru.remkomstroy.service.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record Plan(List<Work> works, List<Edge> dependencies) {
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
            List<Slot> slots, List<String> criticalPath, LocalDate finishExclusive) {}
}
