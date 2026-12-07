package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.RepairHttp;

import java.util.List;

public interface RepairApi {
    String PATH = "/projects";

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    Response create(@Context SecurityContext caller, RepairHttp.CreateProjectRequest request);

    @GET
    @Path("/{projectId}/plan")
    RepairHttp.ProjectPlanResponse plan(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @QueryParam("version") Integer version);

    @GET
    @Path("/{projectId}/versions")
    List<Integer> versions(@Context SecurityContext caller, @PathParam("projectId") long project);

    @POST
    @Path("/{projectId}/plan/confirm")
    void confirm(@Context SecurityContext caller, @PathParam("projectId") long project);

    @POST
    @Path("/{projectId}/plan/approve")
    RepairHttp.ProjectPlanResponse approve(
            @Context SecurityContext caller, @PathParam("projectId") long project);

    @GET
    @Path("/{projectId}/ready-works")
    List<RepairHttp.ReadyWorkResponse> listReadyWorks(
            @Context SecurityContext caller, @PathParam("projectId") long projectId);

    @POST
    @Path("/{projectId}/close")
    void close(@Context SecurityContext caller, @PathParam("projectId") long project);

    @POST
    @Path("/{projectId}/start/{workCode}")
    void start(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code);
}
