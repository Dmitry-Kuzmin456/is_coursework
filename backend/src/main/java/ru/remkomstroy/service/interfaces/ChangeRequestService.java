package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.service.model.ChangeRequestView;
import ru.remkomstroy.service.model.Plan;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface ChangeRequestService {
    record Defect(
            String description,
            Long elementId,
            BigDecimal volume,
            Boolean blocksWork,
            List<Long> photoIds) {}

    record Decision(String decision, String explanation) {}

    record Publish(
            Long workTypeId,
            String name,
            Integer estimatedDays,
            BigDecimal volume,
            Instant tenderDeadline) {}

    record Published(
            int version,
            long addedWorkId,
            Long contractorId,
            List<Long> openedTenders,
            Plan.Schedule schedule) {}

    long reportDefect(String login, long projectId, String code, Defect defect);

    List<ChangeRequestView> list(String login, long project);

    void review(String login, long id, Decision command);

    void resubmit(String login, long id, Defect clarification);

    Published publishChange(String login, long id, Publish command);
}
