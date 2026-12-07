package ru.remkomstroy.service.audit;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import ru.remkomstroy.repo.AuditRepository;
import ru.remkomstroy.service.acceptance.AcceptanceService.AcceptanceCommand;
import ru.remkomstroy.service.plan.RepairService;
import ru.remkomstroy.service.tender.TenderService;

@WorkflowAudit
@Interceptor
@Priority(Interceptor.Priority.APPLICATION)
public class WorkflowAuditInterceptor {
    @Inject AuditRepository audit;

    @AroundInvoke
    public Object record(InvocationContext invocation) throws Exception {
        Object result = invocation.proceed();
        Object[] args = invocation.getParameters();
        String actor;
        Long subject;
        if (args[0] instanceof AcceptanceCommand action) {
            actor = action.target().login();
            subject = action.target().projectId();
        } else {
            actor = (String) args[0];
            subject = args.length > 1 && args[1] instanceof Long id ? id : null;
        }
        if (result instanceof RepairService.ProjectPlan plan) {
            subject = plan.projectId();
        } else if (result instanceof TenderService.Opened tender) {
            subject = tender.tenderId();
        } else if (subject == null && result instanceof Long id) {
            subject = id;
        }
        String service = invocation.getMethod().getDeclaringClass().getSimpleName();
        audit.record(actor, service + "." + invocation.getMethod().getName(), subject);
        return result;
    }
}
