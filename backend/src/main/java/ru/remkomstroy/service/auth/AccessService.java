package ru.remkomstroy.service.auth;

import static ru.remkomstroy.model.WorkflowException.Kind.FORBIDDEN;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.AccessRepository;
import ru.remkomstroy.repo.RepairRepository;

import java.util.Objects;

@ApplicationScoped
public class AccessService {
    @Inject AccessRepository users;

    public long requireActor(String login, String role) {
        return users.actorWithRole(login, role)
                .orElseThrow(
                        () ->
                                new WorkflowException(
                                        FORBIDDEN,
                                        "Пользователь не имеет полномочий для этой операции"));
    }

    public long requireContractor(long actorId) {
        return users.activeContractor(actorId)
                .orElseThrow(
                        () ->
                                new WorkflowException(
                                        FORBIDDEN,
                                        "Пользователь не представляет активного подрядчика"));
    }

    public void requireProjectViewer(String login, long projectId) {
        if (!users.mayViewProject(login, projectId)) {
            throw new WorkflowException(FORBIDDEN, "У пользователя нет доступа к проекту");
        }
    }

    public long requireWorkOwner(String login, RepairRepository.Work work) {
        long actor = requireActor(login, "CONTRACTOR");
        if (!Objects.equals(work.contractorId(), requireContractor(actor))) {
            throw new WorkflowException(FORBIDDEN, "Работа назначена другому подрядчику");
        }
        return actor;
    }
}
