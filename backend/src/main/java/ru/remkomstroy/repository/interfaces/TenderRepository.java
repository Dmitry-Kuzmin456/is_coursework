package ru.remkomstroy.repository.interfaces;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface TenderRepository {

    record InvitationRow(
            long tenderId, String name, Instant deadline, String status, String reason) {}

    record OfferRow(
            long bidId,
            String company,
            BigDecimal price,
            int durationDays,
            LocalDate startDate,
            int warrantyMonths) {}

    record HistoryRow(long late, long reworks, long warrantyClaims) {}

    record CandidateRow(OfferRow offer, long contractorId, HistoryRow history) {}

    record RankingRow(int rank, BigDecimal score, CandidateRow candidate) {}

    record Tender(
            long id,
            long projectId,
            int version,
            String name,
            Instant deadline,
            String status,
            boolean accepting) {}

    record Bid(
            long id,
            long contractorId,
            int durationDays,
            LocalDate startDate,
            Integer rank,
            BigDecimal price) {}

    long projectOf(long id);

    Tender load(long id);

    long insert(long project, int version, String name, Instant deadline);

    void addWork(long tender, long work);

    boolean alreadyOpen(long work);

    List<Long> workIds(long tender);

    int inviteEligible(long tender);

    boolean stillEligible(long tender, long contractor);

    List<InvitationRow> invitations(long contractor);

    void respond(long tender, long contractor, String status, String reason);

    boolean acceptedInvitation(long tender, long contractor);

    long appendBid(
            long tender,
            long contractor,
            BigDecimal price,
            int days,
            LocalDate start,
            int warranty);

    List<CandidateRow> latestOffers(long tender);

    HistoryRow history(long contractor);

    long saveRanking(
            long tender, long admin, Map<String, BigDecimal> weights, List<RankingRow> results);

    Bid bid(long tenderId, long bidId);

    Map<Long, LocalDate> awardedStarts(long project, int version);

    boolean isWinner(long tender, long contractor);

    void recordWinner(long tender, long bid, String justification);

    List<Long> unclosedTenders(long project, int version);

    void status(long id, String expected, String target);
}
