package ru.remkomstroy.service.support;

import java.math.BigDecimal;

@FunctionalInterface
public interface BidCriterion {
    BigDecimal measure(BidRanking.Input input);
}
