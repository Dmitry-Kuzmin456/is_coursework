package ru.remkomstroy.service.plan;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.PlanRepository;
import ru.remkomstroy.repo.RepairRepository;
import ru.remkomstroy.service.audit.WorkflowAudit;
import ru.remkomstroy.service.auth.AccessService;
import ru.remkomstroy.service.validation.Inputs;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class RepairService {

    public record Request(
            String name,
            String defect,
            String priority,
            Long elementId,
            Long workTypeId,
            BigDecimal volume,
            Integer estimatedDays,
            LocalDate requestedFinishOn) {}

    public record ProjectPlan(long projectId, int version, Plan graph, Plan.Schedule schedule) {}

    public record ReadyWork(long id, String workCode, String name, int versionNo) {}

    @Inject AccessService access;
    @Inject RepairRepository repairs;
    @Inject PlanRepository plans;
    @Inject WorkScopeBuilder builder;
    @Inject DependencyPlanner planner;

    @Transactional
    @WorkflowAudit
    public ProjectPlan createRequest(String login, Request request) {
        long admin = access.requireActor(login, "ADMIN");
        Inputs.require(request);
        long element = Inputs.id(request.elementId());
        plans.facilityOf(element);
        String priority = Inputs.text(request.priority(), 10);
        if (!Set.of("LOW", "NORMAL", "HIGH").contains(priority)) {
            throw new WorkflowException(INVALID_INPUT, "Укажите допустимый приоритет");
        }
        Plan draft =
                builder.expand(
                        Inputs.id(request.workTypeId()),
                        element,
                        Inputs.positive(request.volume(), 14, 3),
                        Inputs.days(request.estimatedDays()));
        planner.schedule(draft, LocalDate.now(), Map.of(), Map.of());
        long project =
                plans.createProject(
                        Inputs.text(request.name(), 200),
                        Inputs.text(request.defect(), 5000),
                        priority,
                        element,
                        admin,
                        request.requestedFinishOn());
        Map<Long, Long> ids = new HashMap<>();
        draft.works()
                .forEach(
                        work ->
                                ids.put(
                                        work.id(),
                                        plans.insertWork(project, 1, PlanDataMapper.draft(work))));
        draft.dependencies()
                .forEach(
                        edge -> plans.addDependency(ids.get(edge.before()), ids.get(edge.after())));
        return plan(project, 1);
    }

    @Transactional
    @WorkflowAudit
    public void confirmScope(String login, long projectId) {
        long expert = access.requireActor(login, "EXPERT");
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        requireDraft(project.draft());
        plans.confirm(projectId, project.currentVersion(), expert);
    }

    @Transactional
    @WorkflowAudit
    public ProjectPlan approvePlan(String login, long projectId) {
        long admin = access.requireActor(login, "ADMIN");
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        requireDraft(project.draft());
        var result = plan(projectId, project.currentVersion());
        plans.approve(projectId, project.currentVersion(), admin);
        plans.saveSchedule(PlanDataMapper.scheduleRows(result.schedule()));
        plans.projectStatus(projectId, "DRAFT", "IN_PROGRESS");
        return result;
    }

    @Transactional
    public ProjectPlan viewPlan(String login, long projectId, Integer version) {
        var project = repairs.lockProject(projectId, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, projectId);
        return plan(projectId, version == null ? project.currentVersion() : version);
    }

    @Transactional
    public List<Integer> listVersions(String login, long projectId) {
        repairs.lockProject(projectId, RepairRepository.Lock.READ);
        access.requireProjectViewer(login, projectId);
        return plans.versions(projectId);
    }

    @Transactional
    public List<ReadyWork> listReadyWorks(String login, long projectId) {
        long contractor = access.requireContractor(access.requireActor(login, "CONTRACTOR"));
        var project = repairs.lockProject(projectId, RepairRepository.Lock.READ);
        return project.inProgress()
                ? ready(contractor, projectId, project.currentVersion())
                : List.of();
    }

    @Transactional
    @WorkflowAudit
    public void startWork(String login, long projectId, String code) {
        long contractor = access.requireContractor(access.requireActor(login, "CONTRACTOR"));
        var project = repairs.lockProject(projectId, RepairRepository.Lock.WRITE);
        if (!project.inProgress()) {
            throw new WorkflowException(CONFLICT, "Проект не находится в работе");
        }
        var available =
                ready(contractor, projectId, project.currentVersion()).stream()
                        .filter(work -> work.workCode().equals(code))
                        .findFirst()
                        .orElseThrow(
                                () -> new WorkflowException(CONFLICT, "Работа пока недоступна"));
        plans.workStatus(available.id(), "ASSIGNED", "IN_PROGRESS");
        plans.start(available.id());
    }

    private List<ReadyWork> ready(long contractor, long project, int version) {
        var blocked = plans.blockedWorks(project, version);
        return repairs.findReadyWorks(contractor, project, version).stream()
                .filter(work -> !blocked.contains(work.id()))
                .map(row -> new ReadyWork(row.id(), row.workCode(), row.name(), row.versionNo()))
                .toList();
    }

    private ProjectPlan plan(long projectId, int version) {
        Plan graph = PlanDataMapper.toPlan(plans.loadGraph(projectId, version));
        if (graph.works().isEmpty()) {
            throw new WorkflowException(
                    WorkflowException.Kind.NOT_FOUND, "Версия плана не найдена");
        }
        return new ProjectPlan(
                projectId,
                version,
                graph,
                planner.schedule(graph, LocalDate.now(), Map.of(), Map.of()));
    }

    private void requireDraft(boolean draft) {
        if (!draft) {
            throw new WorkflowException(CONFLICT, "План уже вышел из черновика");
        }
    }
}
