package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class Tender_schema {
    private Tender_schema() {}

    public record CreateTenderRequest(String name, List<Long> workIds, Instant deadline) {}

    public record InvitationRequest(Boolean accepted, String reason) {}

    public record OfferRequest(
            BigDecimal price, Integer durationDays, LocalDate startDate, Integer warrantyMonths) {}

    public record TenderResponse(long tenderId, int invitationCount) {}

    public record RankingResponse(long runId, List<Bid_schema.RankedBid> results) {}

    public record InvitationResponse(
            long tenderId, String name, Instant deadline, String status, String reason) {}

    public record AwardResponse(BigDecimal price, Plan_schema.Schedule schedule) {}

    public record Winner(Long bidId, String justification) {}

    public record InvitationsResponse(int invited) {}

    public record BidResponse(long bidId) {}
}
