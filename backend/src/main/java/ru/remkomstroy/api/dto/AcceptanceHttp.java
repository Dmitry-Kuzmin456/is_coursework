package ru.remkomstroy.api.dto;

import java.time.LocalDate;
import java.util.List;

public final class AcceptanceHttp {
    private AcceptanceHttp() {}

    public record AcceptanceResponse(
            long projectId,
            int versionNo,
            long acceptedCount,
            long remainingCount,
            boolean readyToClose,
            List<Long> unlockedWorks) {}

    public record Submission(List<Long> evidenceIds) {}

    public record ReworkRequest(String remarks, LocalDate deadline) {}

    public record SubmissionResponse(long submissionId) {}
}
