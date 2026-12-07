package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.FORBIDDEN;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.repository.interfaces.AccessRepository;
import ru.remkomstroy.repository.interfaces.RepairRepository;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.support.WorkflowException;

import java.util.Objects;

@ApplicationScoped
public class AccessServiceImpl implements AccessService {
    @Inject AccessRepository users;

    @Override
    public long requireActor(String login, String role) {
        return users.actorWithRole(login, role)
                .orElseThrow(
                        () ->
                                new WorkflowException(
                                        FORBIDDEN,
                                        "Пользователь не имеет полномочий для этой операции"));
    }

    @Override
    public long requireContractor(long actorId) {
        return users.activeContractor(actorId)
                .orElseThrow(
                        () ->
                                new WorkflowException(
                                        FORBIDDEN,
                                        "Пользователь не представляет активного подрядчика"));
    }

    @Override
    public void requireProjectViewer(String login, long projectId) {
        if (!users.mayViewProject(login, projectId)) {
            throw new WorkflowException(FORBIDDEN, "У пользователя нет доступа к проекту");
        }
    }

    @Override
    public long requireWorkOwner(String login, RepairRepository.Work work) {
        long actor = requireActor(login, "CONTRACTOR");
        if (!Objects.equals(work.contractorId(), requireContractor(actor))) {
            throw new WorkflowException(FORBIDDEN, "Работа назначена другому подрядчику");
        }
        return actor;
    }
}
