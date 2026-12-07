package ru.remkomstroy.service.support;

import jakarta.enterprise.context.ApplicationScoped;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@ApplicationScoped
public class BidRanking {
    public record Offer(
            long bidId,
            String company,
            BigDecimal price,
            int durationDays,
            LocalDate startDate,
            int warrantyMonths) {}

    public record History(long late, long reworks, long warrantyClaims) {
        public static final History EMPTY = new History(0, 0, 0);
    }

    public record Input(Offer offer, long contractorId, History history) {}

    public record Result(int rank, BigDecimal score, Input input) {}

    public enum Criterion implements BidCriterion {
        PRICE(input -> input.offer().price()),
        DURATION(input -> BigDecimal.valueOf(input.offer().durationDays())),
        LATE(input -> BigDecimal.valueOf(input.history().late())),
        REWORK(input -> BigDecimal.valueOf(input.history().reworks())),
        WARRANTY(input -> BigDecimal.valueOf(input.history().warrantyClaims()));

        private final Function<Input, BigDecimal> measure;

        Criterion(Function<Input, BigDecimal> measure) {
            this.measure = measure;
        }

        @Override
        public BigDecimal measure(Input input) {
            return measure.apply(input);
        }
    }

    public List<Result> rank(List<Input> offers, Map<? extends BidCriterion, BigDecimal> weights) {
        Map<BidCriterion, BigDecimal> maximums = new HashMap<>();
        weights.keySet()
                .forEach(
                        criterion ->
                                maximums.put(
                                        criterion,
                                        offers.stream()
                                                .map(criterion::measure)
                                                .max(BigDecimal::compareTo)
                                                .orElse(BigDecimal.ZERO)));
        List<Result> scores = new ArrayList<>();
        for (Input input : offers) {
            BigDecimal score = BigDecimal.ZERO;
            for (var entry : weights.entrySet()) {
                var max = maximums.get(entry.getKey());
                if (max.signum() > 0) {
                    var value = entry.getKey().measure(input).divide(max, MathContext.DECIMAL128);
                    score = score.add(value.multiply(entry.getValue()));
                }
            }
            scores.add(new Result(0, score, input));
        }
        scores.sort(
                Comparator.comparing(Result::score)
                        .thenComparing(result -> result.input().offer().bidId()));
        List<Result> ranked = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) {
            var result = scores.get(i);
            ranked.add(new Result(i + 1, result.score(), result.input()));
        }
        return List.copyOf(ranked);
    }
}
