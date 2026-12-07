package ru.remkomstroy.service.catalog;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;
import static ru.remkomstroy.model.WorkflowException.Kind.NOT_FOUND;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.CatalogRepository;
import ru.remkomstroy.repo.PlanRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.plan.DependencyPlanner;
import ru.remkomstroy.service.plan.WorkScopeBuilder;
import ru.remkomstroy.service.validation.Inputs;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class CatalogService {

    public record Facility(String name, String kind, String address) {}

    public record Element(String name, String kind, Long parentId, String location) {}

    public record Contractor(
            String name, String status, List<Long> workTypeIds, Long representativeId) {}

    public record Rule(Long triggerTypeId, Long requiredTypeId, String position) {}

    public record Item(long id, String name) {}

    public record ElementView(long id, String name, long facilityId, Long parentId) {}

    @Inject AccessService access;
    @Inject CatalogRepository catalog;
    @Inject PlanRepository plans;
    @Inject WorkScopeBuilder builder;
    @Inject DependencyPlanner planner;

    public List<Item> facilities() {
        return catalog.facilities().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    public List<Item> workTypes() {
        return catalog.workTypes().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    public List<Item> contractors() {
        return catalog.contractors().stream().map(row -> new Item(row.id(), row.name())).toList();
    }

    public List<ElementView> elements(long facility) {
        return catalog.elements(facility).stream()
                .map(row -> new ElementView(row.id(), row.name(), row.facilityId(), row.parentId()))
                .toList();
    }

    @Transactional
    @WorkflowAudit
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
    public long createContractor(String login, Contractor command) {
        access.requireActor(login, "ADMIN");
        long id = catalog.addContractor(Inputs.text(Inputs.require(command).name(), 200));
        saveContractor(id, command);
        return id;
    }

    @Transactional
    @WorkflowAudit
    public void updateContractor(String login, long id, Contractor command) {
        access.requireActor(login, "ADMIN");
        saveContractor(id, Inputs.require(command));
    }

    @Transactional
    @WorkflowAudit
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
