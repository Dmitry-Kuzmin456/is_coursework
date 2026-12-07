package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.RepairApi;
import ru.remkomstroy.api.dto.RepairHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.RepairService;

import java.util.List;

@Path(RepairApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
public class RepairApiImpl implements RepairApi {
    @Inject RepairService service;
    @Inject ru.remkomstroy.service.interfaces.AcceptanceService acceptance;

    @Override
    public Response create(SecurityContext caller, RepairHttp.CreateProjectRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(
                        HttpMapper.toResponse(
                                service.createRequest(
                                        caller.getUserPrincipal().getName(),
                                        HttpMapper.toCommand(request))))
                .build();
    }

    @Override
    public RepairHttp.ProjectPlanResponse plan(
            SecurityContext caller, long project, Integer version) {
        return HttpMapper.toResponse(
                service.viewPlan(caller.getUserPrincipal().getName(), project, version));
    }

    @Override
    public List<Integer> versions(SecurityContext caller, long project) {
        return service.listVersions(caller.getUserPrincipal().getName(), project);
    }

    @Override
    public void confirm(SecurityContext caller, long project) {
        service.confirmScope(caller.getUserPrincipal().getName(), project);
    }

    @Override
    public RepairHttp.ProjectPlanResponse approve(SecurityContext caller, long project) {
        return HttpMapper.toResponse(
                service.approvePlan(caller.getUserPrincipal().getName(), project));
    }

    @Override
    public List<RepairHttp.ReadyWorkResponse> listReadyWorks(
            SecurityContext caller, long projectId) {
        return service.listReadyWorks(caller.getUserPrincipal().getName(), projectId).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @Override
    public void close(SecurityContext caller, long project) {
        acceptance.closeProject(caller.getUserPrincipal().getName(), project);
    }

    @Override
    public void start(SecurityContext caller, long project, String code) {
        service.startWork(caller.getUserPrincipal().getName(), project, code);
    }
}
