package ru.remkomstroy.repository.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.repository.interfaces.Stage2Repository;
import ru.remkomstroy.repository.entity.RepairProjectEntity;
import ru.remkomstroy.repository.entity.RepairWorkEntity;
import ru.remkomstroy.service.support.WorkflowException;

import java.util.List;

@ApplicationScoped
public class RepairRepositoryImpl implements RepairRepository {
    @PersistenceContext(unitName = "remkomstroy")
    EntityManager entities;

    @Inject Stage2Repository postgres;

    @Override
    public Project lockProject(long projectId, Lock lock) {
        var mode =
                lock == Lock.WRITE ? LockModeType.PESSIMISTIC_WRITE : LockModeType.PESSIMISTIC_READ;
        var project = entities.find(RepairProjectEntity.class, projectId, mode);
        if (project == null) {
            throw new WorkflowException(NOT_FOUND, "Проект не найден");
        }
        return new Project(
                project.currentVersion(),
                project.status(),
                project.elementId(),
                project.authorId());
    }

    @Override
    public Work findCurrentWork(long projectId, int version, String workCode) {
        var rows =
                entities.createQuery(
                                """
                                SELECT w FROM RepairWorkEntity w
                                WHERE w.projectId = :projectId AND w.versionNo = :version
                                  AND w.workCode = :workCode
                                """,
                                RepairWorkEntity.class)
                        .setParameter("projectId", projectId)
                        .setParameter("version", version)
                        .setParameter("workCode", workCode)
                        .setMaxResults(2)
                        .getResultList();
        if (rows.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "В текущей версии проекта такой работы нет");
        }
        if (rows.size() > 1) {
            throw new WorkflowException(
                    CONFLICT, "Код работы неоднозначен в текущей версии проекта");
        }
        var work = rows.getFirst();
        return new Work(
                work.id(), work.status(), work.contractorId(), work.workTypeId(), work.volume());
    }

    @Override
    public List<ReadyRow> findReadyWorks(long contractorId, long projectId, int version) {
        return postgres.readyWorks(contractorId, projectId).stream()
                .filter(work -> work.versionNo() == version)
                .toList();
    }
}
