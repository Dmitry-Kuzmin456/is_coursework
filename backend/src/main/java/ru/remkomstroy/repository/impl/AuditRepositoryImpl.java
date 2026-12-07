package ru.remkomstroy.repository.impl;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.repository.interfaces.AuditRepository;

@ApplicationScoped
public class AuditRepositoryImpl implements AuditRepository {
    @Inject SqlQueries db;

    @Override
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
