package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.service.model.Plan;
import ru.remkomstroy.service.model.ReadyWork;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface RepairService {
    record Request(
            String name,
            String defect,
            String priority,
            Long elementId,
            Long workTypeId,
            BigDecimal volume,
            Integer estimatedDays,
            LocalDate requestedFinishOn) {}

    record ProjectPlan(long projectId, int version, Plan graph, Plan.Schedule schedule) {}

    ProjectPlan createRequest(String login, Request request);

    void confirmScope(String login, long projectId);

    ProjectPlan approvePlan(String login, long projectId);

    ProjectPlan viewPlan(String login, long projectId, Integer version);

    List<Integer> listVersions(String login, long projectId);

    List<ReadyWork> listReadyWorks(String login, long projectId);

    void startWork(String login, long projectId, String code);
}
