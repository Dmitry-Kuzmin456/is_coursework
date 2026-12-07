package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.service.support.BidRanking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface MonitoringService {
    record Alert(long id, long workId, String workCode, Instant plannedEnd, Instant createdAt) {}

    record Warranty(
            long workId,
            String workCode,
            Long contractorId,
            LocalDate acceptedOn,
            LocalDate warrantyUntil,
            boolean late) {}

    record Execution(
            long workId,
            String workCode,
            String status,
            Instant plannedStart,
            Instant plannedEnd,
            Instant startedAt,
            Instant finishedAt) {}

    record ProjectStatus(String status, int version, List<Execution> works) {}

    record Completion(List<Warranty> warranties, Map<Long, BidRanking.History> contractorHistory) {}

    void scanDelays();

    List<Alert> alerts(String login);

    void markRead(String login, long alert);

    ProjectStatus status(String login, long project);

    Completion completion(String login, long project);

    long fileClaim(String login, long project, String code, String description);
}
