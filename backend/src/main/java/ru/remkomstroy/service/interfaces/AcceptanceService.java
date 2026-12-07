package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.service.model.AcceptanceCommand;
import ru.remkomstroy.service.model.AcceptanceSummary;

public interface AcceptanceService {
    long submitForAcceptance(AcceptanceCommand.Submit command);

    void closeProject(String login, long projectId);

    AcceptanceSummary acceptWork(AcceptanceCommand.Accept command);

    void returnForRework(AcceptanceCommand.Rework command);
}
