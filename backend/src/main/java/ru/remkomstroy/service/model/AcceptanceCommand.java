package ru.remkomstroy.service.model;

import java.time.LocalDate;
import java.util.List;

public sealed interface AcceptanceCommand {
    Target target();

    record Target(String login, long projectId, String workCode) {}

    record Accept(Target target) implements AcceptanceCommand {}

    record Rework(Target target, String remarks, LocalDate deadline) implements AcceptanceCommand {}

    record Submit(Target target, List<Long> evidenceIds) implements AcceptanceCommand {}
}
