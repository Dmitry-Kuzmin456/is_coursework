package ru.remkomstroy.repository.interfaces;

public interface AuditRepository {
    void record(String actor, String operation, Long subjectId);
}
