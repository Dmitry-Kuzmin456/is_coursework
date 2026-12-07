package ru.remkomstroy.repo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class AuditRepository {
    @Inject SqlQueries db;

    public void record(String actor, String operation, Long subjectId) {
        db.update(
                """
                INSERT INTO s466402.c_workflow_audit(actor_login,operation,subject_id)
                VALUES (?1,?2,CAST(?3 AS bigint))
                """,
                actor,
                operation,
                subjectId);
    }
}
