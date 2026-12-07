package ru.remkomstroy.repository.interfaces;

import java.math.BigDecimal;
import java.util.List;

public interface RepairRepository {

    record ReadyRow(long id, String workCode, String name, int versionNo) {}

    enum Lock {
        READ,
        WRITE
    }

    record Project(int currentVersion, String status, long elementId, long authorId) {
        public boolean draft() {
            return "DRAFT".equals(status);
        }

        public boolean inProgress() {
            return "IN_PROGRESS".equals(status);
        }
    }

    record Work(long id, String status, Long contractorId, long workTypeId, BigDecimal volume) {
        public boolean awaitingAcceptance() {
            return "ON_ACCEPTANCE".equals(status);
        }
    }

    Project lockProject(long projectId, Lock lock);

    Work findCurrentWork(long projectId, int version, String workCode);

    List<ReadyRow> findReadyWorks(long contractorId, long projectId, int version);
}
