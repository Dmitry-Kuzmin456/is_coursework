package ru.remkomstroy.schema;

import java.time.LocalDate;
import java.util.List;

public final class Acceptance_schema {
    private Acceptance_schema() {}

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
