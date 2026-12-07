package ru.remkomstroy.repository.interfaces;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface MonitoringRepository {

    record AlertRow(long id, long workId, String workCode, Instant plannedEnd, Instant createdAt) {}

    record WarrantyRow(
            long workId,
            String workCode,
            Long contractorId,
            LocalDate acceptedOn,
            LocalDate warrantyUntil,
            boolean late) {}

    record ExecutionRow(
            long workId,
            String workCode,
            String status,
            Instant plannedStart,
            Instant plannedEnd,
            Instant startedAt,
            Instant finishedAt) {}

    void scanDelays();

    List<AlertRow> alerts(long user);

    void markRead(long user, long id);

    List<ExecutionRow> execution(long project, int version);

    List<WarrantyRow> warranties(long project, int version);

    long claim(long actor, long work, String description);
}
