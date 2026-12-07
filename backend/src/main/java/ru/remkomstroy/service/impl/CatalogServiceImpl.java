package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.INVALID_INPUT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.repository.interfaces.CatalogRepository;
import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.service.interfaces.AccessService;
import ru.remkomstroy.service.interfaces.CatalogService;
import ru.remkomstroy.service.support.DependencyPlanner;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.WorkScopeBuilder;
import ru.remkomstroy.service.support.WorkflowAudit;
import ru.remkomstroy.service.support.WorkflowException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class CatalogServiceImpl implements CatalogService {

    @Inject AccessService access;
    @Inject CatalogRepository catalog;
    @Inject PlanRepository plans;
    @Inject WorkScopeBuilder builder;
    @Inject DependencyPlanner planner;

    @Override
    public List<Item> facilities() {
        return catalog.facilities().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    @Override
    public List<Item> workTypes() {
        return catalog.workTypes().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    @Override
    public List<Item> contractors() {
        return catalog.contractors().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    @Override
    public List<ElementView> elements(long facility) {
        return catalog.elements(facility).stream()
                .map(row -> new ElementView(row.id(), row.name(), row.facilityId(), row.parentId()))
                .toList();
    }

    @Transactional
    @WorkflowAudit
    @Override
    public long createFacility(String login, Facility command) {
        access.requireActor(login, "ADMIN");
        Inputs.require(command);
        return catalog.addFacility(
                Inputs.text(command.name(), 200),
                Inputs.text(command.kind(), 100),
                Inputs.text(command.address(), 300));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public long addElement(String login, long facility, Element command) {
        access.requireActor(login, "ADMIN");
        Inputs.require(command);
        if (!catalog.facilityExists(facility)) {
            throw new WorkflowException(NOT_FOUND, "Объект не найден");
        }
        if (command.parentId() != null && plans.facilityOf(command.parentId()) != facility) {
            throw new WorkflowException(INVALID_INPUT, "Родитель относится к другому объекту");
        }
        return catalog.addElement(
                facility,
                command.parentId(),
                Inputs.text(command.name(), 200),
                Inputs.text(command.kind(), 100),
                command.location() == null ? null : Inputs.text(command.location(), 200));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public long addWorkType(String login, String name) {
        access.requireActor(login, "ADMIN");
        long id = catalog.addType(Inputs.text(name, 200));
        if (id == 0) {
            throw new WorkflowException(CONFLICT, "Вид работы уже существует");
        }
        return id;
    }

    @Transactional
    @WorkflowAudit
    @Override
    public long createContractor(String login, Contractor command) {
        access.requireActor(login, "ADMIN");
        long id = catalog.addContractor(Inputs.text(Inputs.require(command).name(), 200));
        saveContractor(id, command);
        return id;
    }

    @Transactional
    @WorkflowAudit
    @Override
    public void updateContractor(String login, long id, Contractor command) {
        access.requireActor(login, "ADMIN");
        saveContractor(id, Inputs.require(command));
    }

    @Transactional
    @WorkflowAudit
    @Override
    public void grantRole(String login, long user, String role) {
        access.requireActor(login, "ADMIN");
        if (!Set.of("ADMIN", "EXPERT", "CONTRACTOR").contains(Inputs.text(role, 16))) {
            throw new WorkflowException(INVALID_INPUT, "Неизвестная роль пользователя");
        }
        if (!catalog.userExists(user)) {
            throw new WorkflowException(NOT_FOUND, "Пользователь не найден");
        }
        catalog.grantRole(user, role);
    }

    @Transactional
    @WorkflowAudit
    @Override
    public void saveRule(String login, Rule command) {
        access.requireActor(login, "EXPERT");
        Inputs.require(command);
        long trigger = Inputs.id(command.triggerTypeId());
        long required = Inputs.id(command.requiredTypeId());
        String position = Inputs.text(command.position(), 8);
        if (trigger == required || !Set.of("BEFORE", "AFTER").contains(position)) {
            throw new WorkflowException(INVALID_INPUT, "Недопустимая зависимость");
        }
        plans.workType(trigger);
        plans.workType(required);
        catalog.saveRule(trigger, required, position);
        planner.schedule(
                builder.expand(trigger, 0, BigDecimal.ONE, 1), LocalDate.now(), Map.of(), Map.of());
    }

    private void saveContractor(long id, Contractor command) {
        String status = command.status() == null ? "ACTIVE" : Inputs.text(command.status(), 8);
        if (!Set.of("ACTIVE", "BLOCKED").contains(status)) {
            throw new WorkflowException(INVALID_INPUT, "Неизвестный статус подрядчика");
        }
        var types = Inputs.ids(command.workTypeIds());
        types.forEach(plans::workType);
        if (!catalog.updateContractor(id, status, types)) {
            throw new WorkflowException(NOT_FOUND, "Подрядчик не найден");
        }
        if (command.representativeId() != null) {
            long user = Inputs.id(command.representativeId());
            if (!catalog.userExists(user)) {
                throw new WorkflowException(NOT_FOUND, "Представитель не найден");
            }
            catalog.addRepresentative(user, id);
            catalog.grantRole(user, "CONTRACTOR");
        }
    }
}
