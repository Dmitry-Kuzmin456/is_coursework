package ru.remkomstroy.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class BidHttp {
    private BidHttp() {}

    public record RankedBid(int rank, BigDecimal score, BidHttp.RankingInput input) {}

    public record RankingInput(BidHttp.Offer offer, long contractorId, BidHttp.History history) {}

    public record Offer(
            long bidId,
            String company,
            BigDecimal price,
            int durationDays,
            LocalDate startDate,
            int warrantyMonths) {}

    public record History(long late, long reworks, long warrantyClaims) {}
}
