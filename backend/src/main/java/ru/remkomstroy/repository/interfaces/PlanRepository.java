package ru.remkomstroy.repository.interfaces;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface PlanRepository {

    record WorkRow(
            long id,
            String code,
            String name,
            long typeId,
            long elementId,
            BigDecimal volume,
            int estimatedDays,
            String status,
            Long contractorId) {}

    record WorkDraft(
            String code,
            String name,
            long typeId,
            long elementId,
            BigDecimal volume,
            int estimatedDays,
            String status,
            Long contractorId) {}

    record DependencyRow(long before, long after) {}

    record GraphRows(List<WorkRow> works, List<DependencyRow> dependencies) {}

    record ScheduleRow(long workId, LocalDate start, LocalDate endExclusive) {}

    record Rule(long trigger, long required, String position) {}

    String workType(long id);

    long facilityOf(long elementId);

    List<Rule> rules();

    long createProject(
            String name,
            String defect,
            String priority,
            long elementId,
            long author,
            LocalDate finish);

    long insertWork(long projectId, int version, WorkDraft work);

    void addDependency(long before, long after);

    GraphRows loadGraph(long projectId, int version);

    void confirm(long project, int version, long expert);

    void approve(long project, int version, long administrator);

    void projectStatus(long project, String expected, String target);

    void workStatus(long work, String expected, String target);

    void assign(long work, long contractor, int days);

    void unassign(long work, long contractor);

    boolean canPerform(long contractor, long typeId);

    Set<Long> blockedWorks(long project, int version);

    boolean predecessorsAccepted(long workId);

    void saveSchedule(List<ScheduleRow> schedule);

    void start(long workId);

    void finish(long workId);

    void reopen(long workId);

    void copySchedule(long oldWork, long newWork);

    List<Integer> versions(long project);
}
