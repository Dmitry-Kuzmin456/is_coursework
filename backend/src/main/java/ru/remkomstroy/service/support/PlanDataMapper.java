package ru.remkomstroy.service.support;

import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.service.model.Plan;

import java.util.List;

public final class PlanDataMapper {
    private PlanDataMapper() {}

    public static Plan toPlan(PlanRepository.GraphRows rows) {
        return new Plan(
                rows.works().stream()
                        .map(
                                row ->
                                        new Plan.Work(
                                                row.id(),
                                                row.code(),
                                                row.name(),
                                                row.typeId(),
                                                row.elementId(),
                                                row.volume(),
                                                row.estimatedDays(),
                                                row.status(),
                                                row.contractorId()))
                        .toList(),
                rows.dependencies().stream()
                        .map(row -> new Plan.Edge(row.before(), row.after()))
                        .toList());
    }

    public static PlanRepository.WorkDraft draft(Plan.Work work) {
        return new PlanRepository.WorkDraft(
                work.code(),
                work.name(),
                work.typeId(),
                work.elementId(),
                work.volume(),
                work.estimatedDays(),
                work.status(),
                work.contractorId());
    }

    public static List<PlanRepository.ScheduleRow> scheduleRows(Plan.Schedule schedule) {
        return schedule.slots().stream()
                .map(
                        slot ->
                                new PlanRepository.ScheduleRow(
                                        slot.workId(), slot.start(), slot.endExclusive()))
                .toList();
    }
}
