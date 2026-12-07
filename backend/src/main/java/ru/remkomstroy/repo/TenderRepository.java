package ru.remkomstroy.repo;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;

import ru.remkomstroy.model.WorkflowException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class TenderRepository {

    public record InvitationRow(
            long tenderId, String name, Instant deadline, String status, String reason) {}

    public record OfferRow(
            long bidId,
            String company,
            BigDecimal price,
            int durationDays,
            LocalDate startDate,
            int warrantyMonths) {}

    public record HistoryRow(long late, long reworks, long warrantyClaims) {}

    public record CandidateRow(OfferRow offer, long contractorId, HistoryRow history) {}

    public record RankingRow(int rank, BigDecimal score, CandidateRow candidate) {}

    public record Tender(
            long id,
            long projectId,
            int version,
            String name,
            Instant deadline,
            String status,
            boolean accepting) {}

    public record Bid(
            long id,
            long contractorId,
            int durationDays,
            LocalDate startDate,
            Integer rank,
            BigDecimal price) {}

    @Inject SqlQueries db;
    @Inject Stage2Repository postgres;

    public long projectOf(long id) {
        var ids = db.values("SELECT project_id FROM s466402.c_tenders WHERE id=?1", id);
        if (ids.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Тендер не найден");
        }
        return number(ids.getFirst());
    }

    public Tender load(long id) {
        var rows =
                db.rows(
                        """
                        SELECT id,project_id,plan_version,name,CAST(EXTRACT(EPOCH FROM response_deadline) AS bigint),
                               status,response_deadline>CURRENT_TIMESTAMP
                        FROM s466402.c_tenders WHERE id=?1
                        """,
                        id);
        if (rows.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Тендер не найден");
        }
        var r = rows.getFirst();
        return new Tender(
                number(r[0]),
                number(r[1]),
                ((Number) r[2]).intValue(),
                (String) r[3],
                Instant.ofEpochSecond(number(r[4])),
                (String) r[5],
                (Boolean) r[6]);
    }

    public long insert(long project, int version, String name, Instant deadline) {
        return db.number(
                """
                INSERT INTO s466402.c_tenders(project_id,plan_version,name,response_deadline,status)
                VALUES (?1,?2,?3,?4,'OPEN') RETURNING id
                """,
                project,
                version,
                name,
                deadline);
    }

    public void addWork(long tender, long work) {
        db.update(
                "INSERT INTO s466402.c_tender_works(tender_id,work_id) VALUES (?1,?2)",
                tender,
                work);
    }

    public boolean alreadyOpen(long work) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_tender_works w
                        JOIN s466402.c_tenders t ON t.id=w.tender_id
                        WHERE w.work_id=?1 AND t.status IN ('DRAFT','OPEN','UNDER_REVIEW')
                        """,
                        work)
                > 0;
    }

    public List<Long> workIds(long tender) {
        return db
                .values(
                        """
                        SELECT work_id FROM s466402.c_tender_works WHERE tender_id=?1 ORDER BY work_id
                        """,
                        tender)
                .stream()
                .map(TenderRepository::number)
                .toList();
    }

    public int inviteEligible(long tender) {
        return db.update(
                """
                INSERT INTO s466402.c_tender_invitations(tender_id,contractor_id)
                SELECT ?1,c.id FROM s466402.c_contractors c
                WHERE c.status='ACTIVE' AND NOT EXISTS (
                    SELECT 1 FROM s466402.c_tender_works tw
                    JOIN s466402.c_repair_works w ON w.id=tw.work_id
                    WHERE tw.tender_id=?1 AND NOT EXISTS (
                        SELECT 1 FROM s466402.c_contractor_work_types ct
                        WHERE ct.contractor_id=c.id AND ct.work_type_id=w.work_type_id
                    )
                ) ON CONFLICT (tender_id,contractor_id) DO NOTHING
                """,
                tender);
    }

    public boolean stillEligible(long tender, long contractor) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_contractors c
                        WHERE c.id=?2 AND c.status='ACTIVE' AND NOT EXISTS (
                            SELECT 1 FROM s466402.c_tender_works tw
                            JOIN s466402.c_repair_works w ON w.id=tw.work_id
                            WHERE tw.tender_id=?1 AND NOT EXISTS (
                                SELECT 1 FROM s466402.c_contractor_work_types ct
                                WHERE ct.contractor_id=c.id AND ct.work_type_id=w.work_type_id
                            )
                        )
                        """,
                        tender,
                        contractor)
                == 1;
    }

    public List<InvitationRow> invitations(long contractor) {
        return db
                .rows(
                        """
                        SELECT i.tender_id,t.name,CAST(EXTRACT(EPOCH FROM t.response_deadline) AS bigint),
                               i.status,i.decline_reason
                        FROM s466402.c_tender_invitations i JOIN s466402.c_tenders t ON t.id=i.tender_id
                        WHERE i.contractor_id=?1 AND t.status='OPEN' ORDER BY t.response_deadline,t.id
                        """,
                        contractor)
                .stream()
                .map(
                        row ->
                                new InvitationRow(
                                        number(row[0]),
                                        (String) row[1],
                                        Instant.ofEpochSecond(number(row[2])),
                                        (String) row[3],
                                        (String) row[4]))
                .toList();
    }

    public void respond(long tender, long contractor, String status, String reason) {
        if (db.update(
                        """
                        UPDATE s466402.c_tender_invitations SET status=?3,responded_at=CURRENT_TIMESTAMP,
                            decline_reason=CAST(?4 AS text) WHERE tender_id=?1 AND contractor_id=?2
                        """,
                        tender,
                        contractor,
                        status,
                        reason)
                != 1) {
            throw new WorkflowException(NOT_FOUND, "Приглашение не найдено");
        }
    }

    public boolean acceptedInvitation(long tender, long contractor) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_tender_invitations
                        WHERE tender_id=?1 AND contractor_id=?2 AND status='ACCEPTED'
                        """,
                        tender,
                        contractor)
                == 1;
    }

    public long appendBid(
            long tender,
            long contractor,
            BigDecimal price,
            int days,
            LocalDate start,
            int warranty) {
        return db.number(
                """
                INSERT INTO s466402.c_bids(price,duration_days,start_date,warranty_months,is_winner,tender_id,contractor_id)
                VALUES (?3,?4,?5,?6,false,?1,?2) RETURNING id
                """,
                tender,
                contractor,
                price,
                days,
                start,
                warranty);
    }

    public List<CandidateRow> latestOffers(long tender) {
        var latest =
                db.rows(
                        """
                        SELECT DISTINCT ON (b.contractor_id) b.id,b.contractor_id
                        FROM s466402.c_bids b
                        JOIN s466402.c_tender_invitations i ON i.tender_id=b.tender_id AND i.contractor_id=b.contractor_id
                        WHERE b.tender_id=?1 AND i.status='ACCEPTED'
                        ORDER BY b.contractor_id,b.id DESC
                        """,
                        tender);
        Map<Long, Long> contractors = new java.util.HashMap<>();
        latest.forEach(row -> contractors.put(number(row[0]), number(row[1])));
        return postgres.tenderOffers(tender).stream()
                .filter(offer -> contractors.containsKey(offer.bidId()))
                .map(
                        offer -> {
                            long contractor = contractors.get(offer.bidId());
                            return new CandidateRow(offer, contractor, history(contractor));
                        })
                .toList();
    }

    public HistoryRow history(long contractor) {
        var row =
                db.rows(
                                """
                                SELECT
                                  (SELECT count(DISTINCT (w.project_id,w.work_code))
                                   FROM s466402.c_work_schedules s JOIN s466402.c_repair_works w ON w.id=s.work_id
                                   WHERE w.contractor_id=?1 AND s.finished_at>s.planned_end_at),
                                  (SELECT count(*) FROM s466402.c_acceptances a
                                   JOIN s466402.c_repair_works w ON w.id=a.work_id
                                   WHERE w.contractor_id=?1 AND a.result='REWORK'),
                                  (SELECT count(*) FROM s466402.c_warranty_claims c
                                   JOIN s466402.c_repair_works w ON w.id=c.work_id WHERE w.contractor_id=?1)
                                """,
                                contractor)
                        .getFirst();
        return new HistoryRow(number(row[0]), number(row[1]), number(row[2]));
    }

    public long saveRanking(
            long tender, long admin, Map<String, BigDecimal> weights, List<RankingRow> results) {
        var jsonWeights = Json.createObjectBuilder();
        weights.forEach(jsonWeights::add);
        long run =
                db.number(
                        """
                        INSERT INTO s466402.c_tender_ranking_runs(tender_id,calculated_by,algorithm_version,weights)
                        VALUES (?1,?2,'weighted-max-v1',CAST(?3 AS jsonb)) RETURNING id
                        """,
                        tender,
                        admin,
                        jsonWeights.build().toString());
        db.update("UPDATE s466402.c_bids SET rank_place=NULL WHERE tender_id=?1", tender);
        for (var result : results) {
            var offer = result.candidate().offer();
            var history = result.candidate().history();
            String snapshot =
                    Json.createObjectBuilder()
                            .add("contractorId", result.candidate().contractorId())
                            .add("price", offer.price())
                            .add("durationDays", offer.durationDays())
                            .add("startDate", offer.startDate().toString())
                            .add("warrantyMonths", offer.warrantyMonths())
                            .add("late", history.late())
                            .add("rework", history.reworks())
                            .add("warranty", history.warrantyClaims())
                            .build()
                            .toString();
            db.update(
                    """
                    INSERT INTO s466402.c_tender_ranking_results(tender_id,run_id,bid_id,input_snapshot,score,rank_place)
                    VALUES (?1,?2,?3,CAST(?4 AS jsonb),?5,?6)
                    """,
                    tender,
                    run,
                    offer.bidId(),
                    snapshot,
                    result.score(),
                    result.rank());
            db.update(
                    "UPDATE s466402.c_bids SET rank_place=?2 WHERE id=?1",
                    offer.bidId(),
                    result.rank());
        }
        return run;
    }

    public Bid bid(long tenderId, long bidId) {
        var rows =
                db.rows(
                        """
                        SELECT id,contractor_id,duration_days,start_date,rank_place,price
                        FROM s466402.c_bids WHERE id=?1 AND tender_id=?2
                        """,
                        bidId,
                        tenderId);
        if (rows.isEmpty()) {
            throw new WorkflowException(NOT_FOUND, "Предложение не найдено");
        }
        var row = rows.getFirst();
        return new Bid(
                number(row[0]),
                number(row[1]),
                ((Number) row[2]).intValue(),
                ((java.sql.Date) row[3]).toLocalDate(),
                (Integer) row[4],
                (BigDecimal) row[5]);
    }

    public Map<Long, LocalDate> awardedStarts(long project, int version) {
        Map<Long, LocalDate> result = new java.util.HashMap<>();
        for (var row :
                db.rows(
                        """
                        SELECT current.id, max(b.start_date) FROM s466402.c_repair_works current
                        JOIN s466402.c_repair_works previous ON previous.project_id=current.project_id
                            AND previous.work_code=current.work_code AND previous.version_no<=current.version_no
                        JOIN s466402.c_tender_works tw ON tw.work_id=previous.id
                        JOIN s466402.c_bids b ON b.tender_id=tw.tender_id AND b.is_winner
                            AND b.contractor_id=current.contractor_id
                        JOIN s466402.c_tenders awarded ON awarded.id=b.tender_id AND awarded.status='CLOSED'
                        WHERE current.project_id=?1 AND current.version_no=?2 GROUP BY current.id
                        """,
                        project,
                        version)) {
            result.put(number(row[0]), ((java.sql.Date) row[1]).toLocalDate());
        }
        return result;
    }

    public boolean isWinner(long tender, long contractor) {
        return db.number(
                        """
                        SELECT count(*) FROM s466402.c_bids WHERE tender_id=?1 AND contractor_id=?2 AND is_winner
                        """,
                        tender,
                        contractor)
                == 1;
    }

    public void recordWinner(long tender, long bid, String justification) {
        db.update(
                """
                UPDATE s466402.c_bids SET is_winner=true,justification=CAST(?3 AS text)
                WHERE tender_id=?1 AND id=?2
                """,
                tender,
                bid,
                justification);
        status(tender, "UNDER_REVIEW", "CLOSED");
    }

    public List<Long> unclosedTenders(long project, int version) {
        return db
                .values(
                        """
                        SELECT id FROM s466402.c_tenders WHERE project_id=?1 AND plan_version=?2
                            AND status IN ('DRAFT','OPEN','UNDER_REVIEW') ORDER BY id
                        """,
                        project,
                        version)
                .stream()
                .map(TenderRepository::number)
                .toList();
    }

    public void status(long id, String expected, String target) {
        if (db.update(
                        """
                        UPDATE s466402.c_tenders SET status=CAST(?3 AS s466402.c_tender_status)
                        WHERE id=?1 AND status=CAST(?2 AS s466402.c_tender_status)
                        """,
                        id,
                        expected,
                        target)
                != 1) {
            throw new WorkflowException(CONFLICT, "Статус тендера изменился");
        }
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
