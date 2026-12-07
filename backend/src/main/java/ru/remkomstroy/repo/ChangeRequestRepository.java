package ru.remkomstroy.repo;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.model.WorkflowException;

import java.math.BigDecimal;
import java.util.List;

@ApplicationScoped
public class ChangeRequestRepository {

    public record ChangeRow(
            long id,
            long projectId,
            long sourceWorkId,
            String workCode,
            long elementId,
            long authorId,
            String description,
            String status,
            String explanation,
            BigDecimal proposedVolume,
            boolean blocksSourceWork,
            Long expertId) {}

    @Inject SqlQueries db;

    public long insert(
            long work,
            long element,
            long actor,
            String description,
            BigDecimal volume,
            boolean blocks) {
        return db.number(
                """
                INSERT INTO s466402.c_change_requests
                    (source_work_id,element_id,author_id,description,status,proposed_volume,blocks_source_work)
                VALUES (?1,?2,?3,?4,'NEW',?5,?6) RETURNING id
                """,
                work,
                element,
                actor,
                description,
                volume,
                blocks);
    }

    public ChangeRow find(long id) {
        var rows =
                db.rows(
                        """
                        SELECT c.id,w.project_id,c.source_work_id,w.work_code,c.element_id,c.author_id,
                               c.description,c.status,c.expert_decision,c.proposed_volume,c.blocks_source_work,c.expert_id
                        FROM s466402.c_change_requests c JOIN s466402.c_repair_works w ON w.id=c.source_work_id
                        WHERE c.id=?1
                        """,
                        id);
        if (rows.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Запрос на изменение не найден");
        }
        return request(rows.getFirst());
    }

    public List<ChangeRow> list(long project) {
        return db
                .rows(
                        """
                        SELECT c.id,w.project_id,c.source_work_id,w.work_code,c.element_id,c.author_id,
                               c.description,c.status,c.expert_decision,c.proposed_volume,c.blocks_source_work,c.expert_id
                        FROM s466402.c_change_requests c JOIN s466402.c_repair_works w ON w.id=c.source_work_id
                        WHERE w.project_id=?1 ORDER BY c.id
                        """,
                        project)
                .stream()
                .map(this::request)
                .toList();
    }

    public void attach(long request, long work, long evidence) {
        if (db.update(
                        """
                        INSERT INTO s466402.c_change_request_evidence(source_work_id,request_id,evidence_id)
                        SELECT work_id,?1,id FROM s466402.c_work_evidence
                        WHERE work_id=?2 AND id=?3 AND kind='PHOTO'
                        ON CONFLICT DO NOTHING
                        """,
                        request,
                        work,
                        evidence)
                != 1) {
            throw new WorkflowException(CONFLICT, "Приложите фотографии с исходной работы");
        }
    }

    public void review(long request, long expert, String decision, String explanation) {
        if (db.update(
                        """
                        UPDATE s466402.c_change_requests SET status=CAST(?3 AS s466402.c_change_request_status),
                            expert_id=?2,expert_decision=?4 WHERE id=?1 AND status='NEW'
                        """,
                        request,
                        expert,
                        decision,
                        explanation)
                != 1) {
            throw new WorkflowException(CONFLICT, "Запрос уже рассмотрен");
        }
    }

    public void resubmit(long request, String description, BigDecimal volume, boolean blocks) {
        if (db.update(
                        """
                        UPDATE s466402.c_change_requests SET status='NEW',description=?2,proposed_volume=?3,
                            blocks_source_work=?4,expert_id=NULL,expert_decision=NULL
                        WHERE id=?1 AND status='NEEDS_CLARIFICATION'
                        """,
                        request,
                        description,
                        volume,
                        blocks)
                != 1) {
            throw new WorkflowException(CONFLICT, "Запрос не находится на уточнении");
        }
    }

    public void done(long request) {
        if (db.update(
                        """
                        UPDATE s466402.c_change_requests SET status='DONE' WHERE id=?1 AND status='APPROVED'
                        """,
                        request)
                != 1) {
            throw new WorkflowException(CONFLICT, "Запрос должен быть одобрен");
        }
    }

    private ChangeRow request(Object[] row) {
        return new ChangeRow(
                number(row[0]),
                number(row[1]),
                number(row[2]),
                (String) row[3],
                number(row[4]),
                number(row[5]),
                (String) row[6],
                (String) row[7],
                (String) row[8],
                (BigDecimal) row[9],
                Boolean.TRUE.equals(row[10]),
                row[11] == null ? null : number(row[11]));
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
