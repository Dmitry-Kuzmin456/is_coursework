package ru.remkomstroy.api;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.schema.Repair_schema;
import ru.remkomstroy.service.plan.RepairService;

import java.util.List;

@Path("/projects")
@Produces(MediaType.APPLICATION_JSON)
public class RepairApi {
    @Inject RepairService service;
    @Inject ru.remkomstroy.service.acceptance.AcceptanceService acceptance;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(
            @Context SecurityContext caller, Repair_schema.CreateProjectRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(
                        HttpMapper.toResponse(
                                service.createRequest(
                                        caller.getUserPrincipal().getName(),
                                        HttpMapper.toCommand(request))))
                .build();
    }

    @GET
    @Path("/{projectId}/plan")
    public Repair_schema.ProjectPlanResponse plan(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @QueryParam("version") Integer version) {
        return HttpMapper.toResponse(
                service.viewPlan(caller.getUserPrincipal().getName(), project, version));
    }

    @GET
    @Path("/{projectId}/versions")
    public List<Integer> versions(
            @Context SecurityContext caller, @PathParam("projectId") long project) {
        return service.listVersions(caller.getUserPrincipal().getName(), project);
    }

    @POST
    @Path("/{projectId}/plan/confirm")
    public void confirm(@Context SecurityContext caller, @PathParam("projectId") long project) {
        service.confirmScope(caller.getUserPrincipal().getName(), project);
    }

    @POST
    @Path("/{projectId}/plan/approve")
    public Repair_schema.ProjectPlanResponse approve(
            @Context SecurityContext caller, @PathParam("projectId") long project) {
        return HttpMapper.toResponse(
                service.approvePlan(caller.getUserPrincipal().getName(), project));
    }

    @GET
    @Path("/{projectId}/ready-works")
    public List<Repair_schema.ReadyWorkResponse> listReadyWorks(
            @Context SecurityContext caller, @PathParam("projectId") long projectId) {
        return service.listReadyWorks(caller.getUserPrincipal().getName(), projectId).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @POST
    @Path("/{projectId}/close")
    public void close(@Context SecurityContext caller, @PathParam("projectId") long project) {
        acceptance.closeProject(caller.getUserPrincipal().getName(), project);
    }

    @POST
    @Path("/{projectId}/start/{workCode}")
    public void start(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code) {
        service.startWork(caller.getUserPrincipal().getName(), project, code);
    }
}
