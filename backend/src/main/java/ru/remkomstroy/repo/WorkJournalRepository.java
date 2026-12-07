package ru.remkomstroy.repo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class WorkJournalRepository {

    public record EntryRow(
            long id,
            LocalDate performedOn,
            String description,
            BigDecimal volume,
            String materials) {}

    public record EvidenceRow(long id, String kind, String fileName, String mediaType) {}

    @Inject SqlQueries db;

    public long append(
            long work,
            long actor,
            LocalDate date,
            String description,
            BigDecimal volume,
            String materials) {
        return db.number(
                """
                INSERT INTO s466402.c_work_log_entries
                    (work_id,author_id,performed_on,description,completed_volume,materials)
                VALUES (?1,?2,?3,?4,CAST(?5 AS numeric),CAST(?6 AS text)) RETURNING id
                """,
                work,
                actor,
                date,
                description,
                volume,
                materials);
    }

    public long upload(
            long work,
            long actor,
            String kind,
            String fileName,
            String contentType,
            byte[] contents) {
        return db.number(
                """
                INSERT INTO s466402.c_work_evidence(work_id,uploader_id,kind,file_name,media_type,content)
                VALUES (?1,?2,?3,?4,?5,?6) RETURNING id
                """,
                work,
                actor,
                kind,
                fileName,
                contentType,
                contents);
    }

    public List<EntryRow> entries(long project, String code, int version) {
        return db
                .rows(
                        """
                        SELECT e.id,e.performed_on,e.description,e.completed_volume,e.materials
                        FROM s466402.c_work_log_entries e JOIN s466402.c_repair_works w ON w.id=e.work_id
                        WHERE w.project_id=?1 AND w.work_code=?2 AND w.version_no<=?3
                        ORDER BY e.performed_on,e.id
                        """,
                        project,
                        code,
                        version)
                .stream()
                .map(
                        row ->
                                new EntryRow(
                                        ((Number) row[0]).longValue(),
                                        ((java.sql.Date) row[1]).toLocalDate(),
                                        (String) row[2],
                                        (BigDecimal) row[3],
                                        (String) row[4]))
                .toList();
    }

    public List<EvidenceRow> evidence(long work) {
        return db
                .rows(
                        """
                        SELECT id,kind,file_name,media_type FROM s466402.c_work_evidence WHERE work_id=?1 ORDER BY id
                        """,
                        work)
                .stream()
                .map(
                        row ->
                                new EvidenceRow(
                                        ((Number) row[0]).longValue(),
                                        (String) row[1],
                                        (String) row[2],
                                        (String) row[3]))
                .toList();
    }

    public byte[] evidenceContents(long work, long evidenceId) {
        List<?> content =
                db.values(
                        """
                        SELECT content FROM s466402.c_work_evidence WHERE work_id=?1 AND id=?2
                        """,
                        work,
                        evidenceId);
        return content.isEmpty() ? null : (byte[]) content.getFirst();
    }

    public long submit(long work, long actor, Set<Long> evidence) {
        long submission =
                db.number(
                        """
                        INSERT INTO s466402.c_acceptance_submissions(work_id,submitted_by) VALUES (?1,?2)
                        RETURNING id
                        """,
                        work,
                        actor);
        for (long evidenceId : evidence) {
            db.update(
                    """
                    INSERT INTO s466402.c_acceptance_submission_evidence(work_id,submission_id,evidence_id)
                    VALUES (?1,?2,?3)
                    """,
                    work,
                    submission,
                    evidenceId);
        }
        return submission;
    }
}
