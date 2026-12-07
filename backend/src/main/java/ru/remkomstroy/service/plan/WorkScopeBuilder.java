package ru.remkomstroy.service.plan;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.repo.PlanRepository;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

@ApplicationScoped
public class WorkScopeBuilder {
    @Inject PlanRepository plans;

    public Plan expand(long initialType, long elementId, BigDecimal volume, int estimatedDays) {
        var rules = plans.rules();
        Map<Long, Plan.Work> work = new LinkedHashMap<>();
        Set<Plan.Edge> edges = new LinkedHashSet<>();
        Queue<Long> pending = new ArrayDeque<>();
        pending.add(initialType);
        while (!pending.isEmpty()) {
            long type = pending.remove();
            if (work.containsKey(type)) {
                continue;
            }
            if (work.size() == 500) {
                throw new WorkflowException(CONFLICT, "План превышает 500 работ");
            }
            work.put(
                    type,
                    new Plan.Work(
                            type,
                            "TYPE-" + type,
                            plans.workType(type),
                            type,
                            elementId,
                            type == initialType ? volume : BigDecimal.ONE,
                            type == initialType ? estimatedDays : 1,
                            "PLANNED",
                            null));
            for (var rule : rules) {
                if (rule.trigger() != type) {
                    continue;
                }
                pending.add(rule.required());
                if (rule.position().equals("BEFORE")) {
                    edges.add(new Plan.Edge(rule.required(), type));
                } else {
                    edges.add(new Plan.Edge(type, rule.required()));
                }
            }
        }
        return new Plan(java.util.List.copyOf(work.values()), java.util.List.copyOf(edges));
    }
}
