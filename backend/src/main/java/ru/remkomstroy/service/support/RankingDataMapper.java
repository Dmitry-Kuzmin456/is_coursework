package ru.remkomstroy.service.support;

import ru.remkomstroy.repository.interfaces.TenderRepository;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;

public final class RankingDataMapper {
    private RankingDataMapper() {}

    public static BidRanking.Input input(TenderRepository.CandidateRow row) {
        var offer = row.offer();
        var history = row.history();
        return new BidRanking.Input(
                new BidRanking.Offer(
                        offer.bidId(),
                        offer.company(),
                        offer.price(),
                        offer.durationDays(),
                        offer.startDate(),
                        offer.warrantyMonths()),
                row.contractorId(),
                new BidRanking.History(
                        history.late(), history.reworks(), history.warrantyClaims()));
    }

    public static TenderRepository.RankingRow result(BidRanking.Result result) {
        var input = result.input();
        var offer = input.offer();
        var history = input.history();
        return new TenderRepository.RankingRow(
                result.rank(),
                result.score(),
                new TenderRepository.CandidateRow(
                        new TenderRepository.OfferRow(
                                offer.bidId(),
                                offer.company(),
                                offer.price(),
                                offer.durationDays(),
                                offer.startDate(),
                                offer.warrantyMonths()),
                        input.contractorId(),
                        new TenderRepository.HistoryRow(
                                history.late(), history.reworks(), history.warrantyClaims())));
    }

    public static Map<String, BigDecimal> weights(Map<BidRanking.Criterion, BigDecimal> weights) {
        return weights.entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().name(), Map.Entry::getValue));
    }
}
