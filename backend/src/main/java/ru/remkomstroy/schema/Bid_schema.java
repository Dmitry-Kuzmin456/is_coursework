package ru.remkomstroy.schema;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class Bid_schema {
    private Bid_schema() {}

    public record RankedBid(int rank, BigDecimal score, Bid_schema.RankingInput input) {}

    public record RankingInput(
            Bid_schema.Offer offer, long contractorId, Bid_schema.History history) {}

    public record Offer(
            long bidId,
            String company,
            BigDecimal price,
            int durationDays,
            LocalDate startDate,
            int warrantyMonths) {}

    public record History(long late, long reworks, long warrantyClaims) {}
}
