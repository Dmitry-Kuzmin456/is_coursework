package ru.remkomstroy.repo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import ru.remkomstroy.repo.RepairRepository.ReadyRow;
import ru.remkomstroy.repo.TenderRepository.OfferRow;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@ApplicationScoped
public class Stage2Repository {

    public record AcceptanceTarget(long workId, long expertId) {}

    public record ReworkDecision(AcceptanceTarget target, String remarks, LocalDate deadline) {}

    public record AcceptanceRow(
            long projectId,
            int versionNo,
            long acceptedCount,
            long remainingCount,
            boolean readyToClose,
            List<Long> unlockedWorkIds) {}

    @PersistenceContext(unitName = "remkomstroy")
    EntityManager entities;

    public List<ReadyRow> readyWorks(long contractorId, long projectId) {
        List<?> rows =
                entities.createNativeQuery(
                                """
                                SELECT id, work_code, name, version_no
                                FROM s466402.ready_repair_works(:contractorId, :projectId)
                                ORDER BY id
                                """)
                        .setParameter("contractorId", contractorId)
                        .setParameter("projectId", projectId)
                        .getResultList();
        return rows.stream()
                .map(Object[].class::cast)
                .map(
                        row ->
                                new ReadyRow(
                                        ((Number) row[0]).longValue(),
                                        (String) row[1],
                                        (String) row[2],
                                        ((Number) row[3]).intValue()))
                .toList();
    }

    public List<OfferRow> tenderOffers(long tenderId) {
        List<?> rows =
                entities.createNativeQuery(
                                """
                                SELECT bid_id, company_name, price, duration_days, start_date, warranty_months
                                FROM s466402.tender_bids(:tenderId)
                                """)
                        .setParameter("tenderId", tenderId)
                        .getResultList();
        return rows.stream()
                .map(Object[].class::cast)
                .map(
                        row ->
                                new OfferRow(
                                        ((Number) row[0]).longValue(),
                                        (String) row[1],
                                        (java.math.BigDecimal) row[2],
                                        ((Number) row[3]).intValue(),
                                        ((java.sql.Date) row[4]).toLocalDate(),
                                        ((Number) row[5]).intValue()))
                .toList();
    }

    public AcceptanceRow acceptWork(AcceptanceTarget target) {
        Object[] row =
                (Object[])
                        entities.createNativeQuery(
                                        """
                                        SELECT project_id, version_no, accepted_count, remaining_count, ready_to_close, unlocked_works
                                        FROM s466402.accept_work_and_check_project(:workId, :expertId)
                                        """)
                                .setParameter("workId", target.workId())
                                .setParameter("expertId", target.expertId())
                                .getSingleResult();
        List<Long> unlockedWorks = Arrays.stream((Number[]) row[5]).map(Number::longValue).toList();
        return new AcceptanceRow(
                ((Number) row[0]).longValue(),
                ((Number) row[1]).intValue(),
                ((Number) row[2]).longValue(),
                ((Number) row[3]).longValue(),
                (Boolean) row[4],
                unlockedWorks);
    }

    public void registerRework(ReworkDecision decision) {
        entities.createNativeQuery(
                        """
                        CALL s466402.register_acceptance(
                            :workId, :expertId, CAST('REWORK' AS s466402.c_acceptance_result), :remarks, :deadline
                        )
                        """)
                .setParameter("workId", decision.target().workId())
                .setParameter("expertId", decision.target().expertId())
                .setParameter("remarks", decision.remarks())
                .setParameter("deadline", decision.deadline())
                .executeUpdate();
    }
}
