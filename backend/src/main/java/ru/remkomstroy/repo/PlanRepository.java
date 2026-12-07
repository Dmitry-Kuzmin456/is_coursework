package ru.remkomstroy.repo;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.model.WorkflowException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
public class PlanRepository {

    public record WorkRow(
            long id,
            String code,
            String name,
            long typeId,
            long elementId,
            BigDecimal volume,
            int estimatedDays,
            String status,
            Long contractorId) {}

    public record WorkDraft(
            String code,
            String name,
            long typeId,
            long elementId,
            BigDecimal volume,
            int estimatedDays,
            String status,
            Long contractorId) {}

    public record DependencyRow(long before, long after) {}

    public record GraphRows(List<WorkRow> works, List<DependencyRow> dependencies) {}

    public record ScheduleRow(long workId, LocalDate start, LocalDate endExclusive) {}

    public record Rule(long trigger, long required, String position) {}

    @Inject SqlQueries db;

    public String workType(long id) {
        List<?> names = db.values("SELECT name FROM s466402.c_work_types WHERE id = ?1", id);
        if (names.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Вид работы не найден");
        }
        return (String) names.getFirst();
    }

    public long facilityOf(long elementId) {
        List<?> rows =
                db.values(
                        "SELECT facility_id FROM s466402.c_facility_elements WHERE id=?1",
                        elementId);
        if (rows.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Элемент объекта не найден");
        }
        return ((Number) rows.getFirst()).longValue();
    }

    public List<Rule> rules() {
        return db
                .rows(
                        """
                        SELECT trigger_type_id, required_type_id, position
                        FROM s466402.c_work_type_rules ORDER BY trigger_type_id, required_type_id
                        """)
                .stream()
                .map(row -> new Rule(number(row[0]), number(row[1]), (String) row[2]))
                .toList();
    }

    public long createProject(
            String name,
            String defect,
            String priority,
            long elementId,
            long author,
            LocalDate finish) {
        return db.number(
                """
                INSERT INTO s466402.c_repair_projects
                    (name, defect_description, priority, status, element_id, author_id, requested_finish_on)
                VALUES (?1, ?2, CAST(?3 AS s466402.c_project_priority), 'DRAFT', ?4, ?5, CAST(?6 AS date))
                RETURNING id
                """,
                name,
                defect,
                priority,
                elementId,
                author,
                finish);
    }

    public long insertWork(long projectId, int version, WorkDraft work) {
        return db.number(
                """
                INSERT INTO s466402.c_repair_works
                    (project_id, version_no, work_code, name, work_type_id, element_id, volume,
                     estimated_days, status, contractor_id)
                VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, CAST(?9 AS s466402.c_repair_work_status), CAST(?10 AS bigint))
                RETURNING id
                """,
                projectId,
                version,
                work.code(),
                work.name(),
                work.typeId(),
                work.elementId(),
                work.volume(),
                work.estimatedDays(),
                work.status(),
                work.contractorId());
    }

    public void addDependency(long before, long after) {
        db.update(
                """
                INSERT INTO s466402.c_work_dependencies (predecessor_id, successor_id) VALUES (?1, ?2)
                """,
                before,
                after);
    }

    public GraphRows loadGraph(long projectId, int version) {
        List<WorkRow> works =
                db
                        .rows(
                                """
                                SELECT id, work_code, name, work_type_id, element_id, volume, estimated_days, status, contractor_id
                                FROM s466402.c_repair_works WHERE project_id=?1 AND version_no=?2 ORDER BY id
                                """,
                                projectId,
                                version)
                        .stream()
                        .map(
                                row ->
                                        new WorkRow(
                                                number(row[0]),
                                                (String) row[1],
                                                (String) row[2],
                                                number(row[3]),
                                                number(row[4]),
                                                (BigDecimal) row[5],
                                                ((Number) row[6]).intValue(),
                                                (String) row[7],
                                                row[8] == null ? null : number(row[8])))
                        .toList();
        List<DependencyRow> edges =
                db
                        .rows(
                                """
                                SELECT d.predecessor_id, d.successor_id
                                FROM s466402.c_work_dependencies d
                                JOIN s466402.c_repair_works w ON w.id=d.successor_id
                                WHERE w.project_id=?1 AND w.version_no=?2 ORDER BY d.predecessor_id, d.successor_id
                                """,
                                projectId,
                                version)
                        .stream()
                        .map(row -> new DependencyRow(number(row[0]), number(row[1])))
                        .toList();
        return new GraphRows(works, edges);
    }

    public void confirm(long project, int version, long expert) {
        db.update(
                """
                INSERT INTO s466402.c_plan_approvals(project_id,version_no,expert_id)
                VALUES (?1,?2,?3)
                ON CONFLICT (project_id,version_no) DO NOTHING
                """,
                project,
                version,
                expert);
    }

    public void approve(long project, int version, long administrator) {
        requireChanged(
                db.update(
                        """
                        UPDATE s466402.c_plan_approvals SET administrator_id=?3, approved_at=CURRENT_TIMESTAMP
                        WHERE project_id=?1 AND version_no=?2 AND approved_at IS NULL
                        """,
                        project,
                        version,
                        administrator),
                "Эксперт должен подтвердить состав текущего плана");
    }

    public void projectStatus(long project, String expected, String target) {
        requireChanged(
                db.update(
                        """
                        UPDATE s466402.c_repair_projects SET status=CAST(?3 AS s466402.c_project_status)
                        WHERE id=?1 AND status=CAST(?2 AS s466402.c_project_status)
                        """,
                        project,
                        expected,
                        target),
                "Статус проекта изменился");
    }

    public void workStatus(long work, String expected, String target) {
        requireChanged(
                db.update(
                        """
                        UPDATE s466402.c_repair_works SET status=CAST(?3 AS s466402.c_repair_work_status)
                        WHERE id=?1 AND status=CAST(?2 AS s466402.c_repair_work_status)
                        """,
                        work,
                        expected,
                        target),
                "Статус работы изменился");
    }

    public void assign(long work, long contractor, int days) {
        requireChanged(
                db.update(
                        """
                        UPDATE s466402.c_repair_works
                        SET contractor_id=?2, status='ASSIGNED', estimated_days=?3
                        WHERE id=?1 AND status='PLANNED'
                        """,
                        work,
                        contractor,
                        days),
                "Одну из работ уже назначили");
    }

    public void unassign(long work, long contractor) {
        requireChanged(
                db.update(
                        """
                        UPDATE s466402.c_repair_works SET status='PLANNED',contractor_id=NULL
                        WHERE id=?1 AND contractor_id=?2 AND status='ASSIGNED'
                        """,
                        work,
                        contractor),
                "Нельзя отменить назначение после начала работ");
    }

    public boolean canPerform(long contractor, long typeId) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_contractors c
                        JOIN s466402.c_contractor_work_types t ON t.contractor_id=c.id
                        WHERE c.id=?1 AND c.status='ACTIVE' AND t.work_type_id=?2
                        """,
                        contractor,
                        typeId)
                == 1;
    }

    public Set<Long> blockedWorks(long project, int version) {
        return db
                .values(
                        """
                        WITH RECURSIVE blocked(id) AS (
                            SELECT current.id FROM s466402.c_change_requests request
                            JOIN s466402.c_repair_works original ON original.id=request.source_work_id
                            JOIN s466402.c_repair_works current
                              ON current.project_id=original.project_id AND current.work_code=original.work_code
                            WHERE current.project_id=?1 AND current.version_no=?2
                              AND request.blocks_source_work IS TRUE
                              AND request.status IN ('NEW','NEEDS_CLARIFICATION','APPROVED')
                            UNION
                            SELECT dependency.successor_id FROM blocked
                            JOIN s466402.c_work_dependencies dependency ON dependency.predecessor_id=blocked.id
                            JOIN s466402.c_repair_works next ON next.id=dependency.successor_id
                            WHERE next.project_id=?1 AND next.version_no=?2
                        ) SELECT id FROM blocked
                        """,
                        project,
                        version)
                .stream()
                .map(PlanRepository::number)
                .collect(Collectors.toSet());
    }

    public boolean predecessorsAccepted(long workId) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_work_dependencies dependency
                        JOIN s466402.c_repair_works predecessor ON predecessor.id=dependency.predecessor_id
                        WHERE dependency.successor_id=?1 AND predecessor.status<>'ACCEPTED'
                        """,
                        workId)
                == 0;
    }

    public void saveSchedule(List<ScheduleRow> schedule) {
        for (var slot : schedule) {
            db.update(
                    """
                    INSERT INTO s466402.c_work_schedules(work_id, planned_start_at, planned_end_at)
                    VALUES (?1, CAST(?2 AS date) AT TIME ZONE 'Europe/Moscow',
                                CAST(?3 AS date) AT TIME ZONE 'Europe/Moscow')
                    ON CONFLICT(work_id) DO UPDATE SET planned_start_at=excluded.planned_start_at,
                        planned_end_at=excluded.planned_end_at
                    WHERE c_work_schedules.started_at IS NULL
                    """,
                    slot.workId(),
                    slot.start(),
                    slot.endExclusive());
        }
    }

    public void start(long workId) {
        db.update(
                """
                INSERT INTO s466402.c_work_schedules(work_id,planned_start_at,planned_end_at,started_at)
                SELECT id,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP+estimated_days*INTERVAL '1 day',CURRENT_TIMESTAMP
                FROM s466402.c_repair_works WHERE id=?1
                ON CONFLICT(work_id) DO UPDATE SET started_at=COALESCE(c_work_schedules.started_at,excluded.started_at),
                    finished_at=NULL
                """,
                workId);
    }

    public void finish(long workId) {
        start(workId);
        db.update(
                "UPDATE s466402.c_work_schedules SET finished_at=CURRENT_TIMESTAMP WHERE"
                        + " work_id=?1",
                workId);
    }

    public void reopen(long workId) {
        db.update("UPDATE s466402.c_work_schedules SET finished_at=NULL WHERE work_id=?1", workId);
    }

    public void copySchedule(long oldWork, long newWork) {
        db.update(
                """
                INSERT INTO s466402.c_work_schedules
                    (work_id, planned_start_at, planned_end_at, started_at, finished_at)
                SELECT ?2, planned_start_at, planned_end_at, started_at, finished_at
                FROM s466402.c_work_schedules WHERE work_id=?1
                """,
                oldWork,
                newWork);
    }

    public List<Integer> versions(long project) {
        return db
                .values(
                        """
                        SELECT DISTINCT version_no FROM s466402.c_repair_works WHERE project_id=?1 ORDER BY version_no
                        """,
                        project)
                .stream()
                .map(value -> ((Number) value).intValue())
                .toList();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static void requireChanged(int rows, String message) {
        if (rows != 1) {
            throw new WorkflowException(CONFLICT, message);
        }
    }
}
