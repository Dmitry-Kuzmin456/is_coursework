package ru.remkomstroy.repository.interfaces;

import ru.remkomstroy.repository.interfaces.RepairRepository.ReadyRow;
import ru.remkomstroy.repository.interfaces.TenderRepository.OfferRow;

import java.util.List;

public interface Stage2Repository extends AcceptanceRepository {
    List<ReadyRow> readyWorks(long contractorId, long projectId);

    List<OfferRow> tenderOffers(long tenderId);
}
