package ru.remkomstroy.service.support;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.repository.interfaces.PlanRepository;
import ru.remkomstroy.service.model.Plan;

import java.util.HashMap;
import java.util.Map;

@ApplicationScoped
public class PlanVersionFactory {
    public record Version(Map<Long, Long> migratedIds, long addedWorkId) {}

    @Inject PlanRepository plans;

    public Version copy(
            long project,
            int newVersion,
            Plan oldGraph,
            long sourceId,
            Plan.Work addition,
            boolean blocksSource) {
        Map<Long, Long> ids = new HashMap<>();
        for (var work : oldGraph.works()) {
            long copy = plans.insertWork(project, newVersion, PlanDataMapper.draft(work));
            ids.put(work.id(), copy);
            plans.copySchedule(work.id(), copy);
        }
        for (var dependency : oldGraph.dependencies()) {
            plans.addDependency(ids.get(dependency.before()), ids.get(dependency.after()));
        }
        long added = plans.insertWork(project, newVersion, PlanDataMapper.draft(addition));
        if (blocksSource) {
            plans.addDependency(added, ids.get(sourceId));
        }
        return new Version(Map.copyOf(ids), added);
    }
}
