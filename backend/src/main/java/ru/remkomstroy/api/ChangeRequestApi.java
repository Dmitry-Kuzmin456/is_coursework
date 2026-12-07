package ru.remkomstroy.api;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.schema.ChangeRequest_schema;
import ru.remkomstroy.service.plan.ChangeRequestService;

import java.util.List;

@Path("/changes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChangeRequestApi {
    @Inject ChangeRequestService service;

    @POST
    @Path("/projects/{projectId}/works/{workCode}")
    public ChangeRequest_schema.ReportedResponse report(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            ChangeRequest_schema.DefectRequest defect) {
        return new ChangeRequest_schema.ReportedResponse(
                service.reportDefect(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(defect)));
    }

    @GET
    @Path("/projects/{projectId}")
    public List<ChangeRequest_schema.ChangeResponse> list(
            @Context SecurityContext caller, @PathParam("projectId") long project) {
        return service.list(caller.getUserPrincipal().getName(), project).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @POST
    @Path("/{id}/review")
    public void review(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequest_schema.DecisionRequest decision) {
        service.review(
                caller.getUserPrincipal().getName(), request, HttpMapper.toCommand(decision));
    }

    @POST
    @Path("/{id}/clarify")
    public void clarify(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequest_schema.DefectRequest clarification) {
        service.resubmit(
                caller.getUserPrincipal().getName(), request, HttpMapper.toCommand(clarification));
    }

    @POST
    @Path("/{id}/publish")
    public ChangeRequest_schema.PublishedResponse publish(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequest_schema.PublishRequest change) {
        return HttpMapper.toResponse(
                service.publishChange(
                        caller.getUserPrincipal().getName(),
                        request,
                        HttpMapper.toCommand(change)));
    }
}
