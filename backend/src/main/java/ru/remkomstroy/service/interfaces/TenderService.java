package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.service.model.Plan;
import ru.remkomstroy.service.model.TenderInvitation;
import ru.remkomstroy.service.support.BidRanking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface TenderService {
    record Create(String name, List<Long> workIds, Instant deadline) {}

    record InvitationResponse(Boolean accepted, String reason) {}

    record Offer(
            BigDecimal price, Integer durationDays, LocalDate startDate, Integer warrantyMonths) {}

    record Opened(long tenderId, int invitationCount) {}

    record Ranking(long runId, List<BidRanking.Result> results) {}

    record AwardPreview(BigDecimal price, Plan.Schedule schedule) {}

    Opened createTender(String actor, long project, Create command);

    int inviteEligibleContractors(String actor, long tenderId);

    List<TenderInvitation> invitations(String actor);

    void respond(String actor, long tenderId, InvitationResponse command);

    long submitBid(String actor, long tenderId, Offer command);

    Ranking rankBids(String actor, long tenderId, Map<String, BigDecimal> weights);

    AwardPreview previewAward(String actor, long tenderId, long bidId);

    AwardPreview selectWinner(String actor, long tenderId, long bidId, String justification);

    void cancelTender(String actor, long tenderId);

    Opened refuseAward(String actor, long tenderId);

    List<Long> reissueTenders(
            long projectId, int oldVersion, int newVersion, Map<Long, Long> idMap);

    Opened open(long projectId, int version, String name, Instant deadline, Iterable<Long> works);
}
