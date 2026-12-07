package ru.remkomstroy.repo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@ApplicationScoped
public class MonitoringRepository {

    public record AlertRow(
            long id, long workId, String workCode, Instant plannedEnd, Instant createdAt) {}

    public record WarrantyRow(
            long workId,
            String workCode,
            Long contractorId,
            LocalDate acceptedOn,
            LocalDate warrantyUntil,
            boolean late) {}

    public record ExecutionRow(
            long workId,
            String workCode,
            String status,
            Instant plannedStart,
            Instant plannedEnd,
            Instant startedAt,
            Instant finishedAt) {}

    @Inject SqlQueries db;

    public void scanDelays() {
        db.update(
                """
                INSERT INTO s466402.c_work_delay_alerts(work_id,recipient_id,planned_end_at)
                SELECT w.id,p.author_id,s.planned_end_at FROM s466402.c_work_schedules s
                JOIN s466402.c_repair_works w ON w.id=s.work_id
                JOIN s466402.c_repair_projects p ON p.id=w.project_id AND p.current_version=w.version_no
                WHERE p.status='IN_PROGRESS' AND w.status NOT IN ('ACCEPTED','CANCELLED')
                  AND s.finished_at IS NULL AND s.planned_end_at<CURRENT_TIMESTAMP
                ON CONFLICT(work_id,recipient_id,planned_end_at) DO NOTHING
                """);
    }

    public List<AlertRow> alerts(long user) {
        return db
                .rows(
                        """
                        SELECT a.id,w.id,w.work_code,CAST(EXTRACT(EPOCH FROM a.planned_end_at) AS bigint),
                               CAST(EXTRACT(EPOCH FROM a.created_at) AS bigint)
                        FROM s466402.c_work_delay_alerts a JOIN s466402.c_repair_works w ON w.id=a.work_id
                        WHERE a.recipient_id=?1 AND a.read_at IS NULL ORDER BY a.created_at,a.id
                        """,
                        user)
                .stream()
                .map(
                        row ->
                                new AlertRow(
                                        number(row[0]),
                                        number(row[1]),
                                        (String) row[2],
                                        instant(row[3]),
                                        instant(row[4])))
                .toList();
    }

    public void markRead(long user, long id) {
        db.update(
                """
                UPDATE s466402.c_work_delay_alerts SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP)
                WHERE recipient_id=?1 AND id=?2
                """,
                user,
                id);
    }

    public List<ExecutionRow> execution(long project, int version) {
        return db
                .rows(
                        """
                        SELECT w.id,w.work_code,w.status,CAST(EXTRACT(EPOCH FROM s.planned_start_at) AS bigint),
                               CAST(EXTRACT(EPOCH FROM s.planned_end_at) AS bigint),
                               CAST(EXTRACT(EPOCH FROM s.started_at) AS bigint),
                               CAST(EXTRACT(EPOCH FROM s.finished_at) AS bigint)
                        FROM s466402.c_repair_works w LEFT JOIN s466402.c_work_schedules s ON s.work_id=w.id
                        WHERE w.project_id=?1 AND w.version_no=?2 ORDER BY w.id
                        """,
                        project,
                        version)
                .stream()
                .map(
                        r ->
                                new ExecutionRow(
                                        number(r[0]),
                                        (String) r[1],
                                        (String) r[2],
                                        instant(r[3]),
                                        instant(r[4]),
                                        instant(r[5]),
                                        instant(r[6])))
                .toList();
    }

    public List<WarrantyRow> warranties(long project, int version) {
        return db
                .rows(
                        """
                        SELECT w.id,w.work_code,w.contractor_id,accepted.date,
                               CAST(accepted.date + offer.months*INTERVAL '1 month' AS date),
                               COALESCE(s.finished_at>s.planned_end_at,false)
                        FROM s466402.c_repair_works w
                        LEFT JOIN s466402.c_work_schedules s ON s.work_id=w.id
                        LEFT JOIN LATERAL (
                            SELECT max(a.acceptance_date) AS date FROM s466402.c_acceptances a
                            JOIN s466402.c_repair_works previous ON previous.id=a.work_id
                            WHERE previous.project_id=w.project_id AND previous.work_code=w.work_code
                              AND previous.version_no<=w.version_no AND a.result='ACCEPTED'
                        ) accepted ON true
                        LEFT JOIN LATERAL (
                            SELECT b.warranty_months AS months FROM s466402.c_bids b
                            JOIN s466402.c_tenders awarded ON awarded.id=b.tender_id AND awarded.status='CLOSED'
                            JOIN s466402.c_tender_works tw ON tw.tender_id=b.tender_id
                            JOIN s466402.c_repair_works previous ON previous.id=tw.work_id
                            WHERE b.is_winner AND b.contractor_id=w.contractor_id
                              AND previous.project_id=w.project_id AND previous.work_code=w.work_code
                              AND previous.version_no<=w.version_no
                            ORDER BY previous.version_no DESC,b.id DESC LIMIT 1
                        ) offer ON true
                        WHERE w.project_id=?1 AND w.version_no=?2 AND w.status='ACCEPTED' ORDER BY w.id
                        """,
                        project,
                        version)
                .stream()
                .map(
                        r ->
                                new WarrantyRow(
                                        number(r[0]),
                                        (String) r[1],
                                        r[2] == null ? null : number(r[2]),
                                        date(r[3]),
                                        date(r[4]),
                                        (Boolean) r[5]))
                .toList();
    }

    public long claim(long actor, long work, String description) {
        return db.number(
                """
                INSERT INTO s466402.c_warranty_claims(work_id,author_id,description) VALUES (?1,?2,?3)
                RETURNING id
                """,
                work,
                actor,
                description);
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static Instant instant(Object value) {
        return value == null ? null : Instant.ofEpochSecond(number(value));
    }

    private static LocalDate date(Object value) {
        return value == null ? null : ((java.sql.Date) value).toLocalDate();
    }
}
