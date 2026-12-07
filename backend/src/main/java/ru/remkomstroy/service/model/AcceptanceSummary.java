package ru.remkomstroy.service.model;

import java.util.List;

public record AcceptanceSummary(
        long projectId,
        int versionNo,
        long acceptedCount,
        long remainingCount,
        boolean readyToClose,
        List<Long> unlockedWorks) {}
