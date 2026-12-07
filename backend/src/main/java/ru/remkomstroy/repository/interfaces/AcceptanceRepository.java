package ru.remkomstroy.repository.interfaces;

import java.time.LocalDate;
import java.util.List;

public interface AcceptanceRepository {

    record AcceptanceTarget(long workId, long expertId) {}

    record ReworkDecision(AcceptanceTarget target, String remarks, LocalDate deadline) {}

    record AcceptanceRow(
            long projectId,
            int versionNo,
            long acceptedCount,
            long remainingCount,
            boolean readyToClose,
            List<Long> unlockedWorkIds) {}

    AcceptanceRow acceptWork(AcceptanceTarget target);

    void registerRework(ReworkDecision decision);
}
