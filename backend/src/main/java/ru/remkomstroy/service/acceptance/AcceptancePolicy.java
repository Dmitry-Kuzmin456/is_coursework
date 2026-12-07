package ru.remkomstroy.service.acceptance;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.service.journal.WorkJournalService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@ApplicationScoped
public class AcceptancePolicy {
    public void checkSubmission(
            BigDecimal requiredVolume,
            List<WorkJournalService.JournalEntry> entries,
            List<WorkJournalService.Evidence> evidence,
            Set<Long> selected) {
        var files = evidence.stream().filter(file -> selected.contains(file.id())).toList();
        var kinds =
                files.stream()
                        .map(WorkJournalService.Evidence::kind)
                        .collect(java.util.stream.Collectors.toSet());
        if (files.size() != selected.size()
                || !kinds.containsAll(Set.of("PHOTO", "ACT", "TEST_REPORT"))) {
            throw new WorkflowException(
                    CONFLICT, "Нужны фото, акт и результат испытаний по этой работе");
        }
        BigDecimal completed =
                entries.stream()
                        .map(WorkJournalService.JournalEntry::volume)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (completed.compareTo(requiredVolume) < 0) {
            throw new WorkflowException(CONFLICT, "В журнале указан неполный объём работ");
        }
    }

    public void checkClosure(Plan graph) {
        if (graph.works().stream().noneMatch(work -> work.status().equals("ACCEPTED"))
                || graph.works().stream()
                        .anyMatch(
                                work -> !Set.of("ACCEPTED", "CANCELLED").contains(work.status()))) {
            throw new WorkflowException(
                    CONFLICT, "В проекте остались непринятые обязательные работы");
        }
    }
}
