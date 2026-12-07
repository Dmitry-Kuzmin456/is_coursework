package ru.remkomstroy.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class TenderHttp {
    private TenderHttp() {}

    public record CreateTenderRequest(String name, List<Long> workIds, Instant deadline) {}

    public record InvitationRequest(Boolean accepted, String reason) {}

    public record OfferRequest(
            BigDecimal price, Integer durationDays, LocalDate startDate, Integer warrantyMonths) {}

    public record TenderResponse(long tenderId, int invitationCount) {}

    public record RankingResponse(long runId, List<BidHttp.RankedBid> results) {}

    public record InvitationResponse(
            long tenderId, String name, Instant deadline, String status, String reason) {}

    public record AwardResponse(BigDecimal price, PlanHttp.Schedule schedule) {}

    public record Winner(Long bidId, String justification) {}

    public record InvitationsResponse(int invited) {}

    public record BidResponse(long bidId) {}
}
