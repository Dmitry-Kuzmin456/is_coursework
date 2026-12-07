package ru.remkomstroy.service.plan;

import static ru.remkomstroy.model.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

@ApplicationScoped
public class DependencyPlanner {
    public Plan.Schedule schedule(
            Plan graph,
            LocalDate start,
            Map<Long, LocalDate> earliest,
            Map<Long, Integer> durations) {
        Map<Long, Plan.Work> workById = new LinkedHashMap<>();
        Map<Long, Integer> incoming = new HashMap<>();
        Map<Long, List<Long>> successors = new HashMap<>();
        for (var work : graph.works()) {
            workById.put(work.id(), work);
            incoming.put(work.id(), 0);
        }
        for (var edge : graph.dependencies()) {
            if (!incoming.containsKey(edge.before()) || !incoming.containsKey(edge.after())) {
                throw new WorkflowException(
                        CONFLICT, "Зависимость указывает на работу вне текущего плана");
            }
            successors
                    .computeIfAbsent(edge.before(), ignored -> new ArrayList<>())
                    .add(edge.after());
            incoming.merge(edge.after(), 1, Integer::sum);
        }

        PriorityQueue<Long> ready = new PriorityQueue<>();
        incoming.forEach(
                (id, count) -> {
                    if (count == 0) {
                        ready.add(id);
                    }
                });
        Map<Long, LocalDate> starts = new HashMap<>(earliest);
        Map<Long, Long> previous = new HashMap<>();
        List<Plan.Slot> slots = new ArrayList<>();
        LocalDate finish = start;
        Long last = null;
        while (!ready.isEmpty()) {
            long id = ready.remove();
            var work = workById.get(id);
            LocalDate slotStart = starts.getOrDefault(id, start);
            if (slotStart.isBefore(start)) {
                slotStart = start;
            }
            LocalDate slotEnd =
                    slotStart.plusDays(durations.getOrDefault(id, work.estimatedDays()));
            slots.add(new Plan.Slot(id, work.code(), slotStart, slotEnd));
            if (slotEnd.isAfter(finish)) {
                finish = slotEnd;
                last = id;
            }
            for (long next : successors.getOrDefault(id, List.of())) {
                LocalDate known = starts.getOrDefault(next, start);
                if (slotEnd.isAfter(known)
                        || (slotEnd.equals(known) && !previous.containsKey(next))) {
                    starts.put(next, slotEnd);
                    previous.put(next, id);
                }
                if (incoming.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        if (slots.size() != workById.size()) {
            throw new WorkflowException(CONFLICT, "В плане есть цикл зависимостей");
        }
        List<String> criticalPath = new ArrayList<>();
        while (last != null) {
            criticalPath.add(workById.get(last).code());
            last = previous.get(last);
        }
        Collections.reverse(criticalPath);
        return new Plan.Schedule(List.copyOf(slots), List.copyOf(criticalPath), finish);
    }
}
