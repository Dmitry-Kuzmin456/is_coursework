package ru.remkomstroy.api;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.schema.Acceptance_schema;
import ru.remkomstroy.service.acceptance.AcceptanceService;
import ru.remkomstroy.service.acceptance.AcceptanceService.AcceptanceCommand;

@Path("/projects/{projectId}/works/{workCode}")
@Produces(MediaType.APPLICATION_JSON)
public class AcceptanceApi {
    @Inject AcceptanceService service;

    @POST
    @Path("/accept")
    public Acceptance_schema.AcceptanceResponse acceptWork(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            @PathParam("workCode") String workCode) {
        return HttpMapper.toResponse(
                service.acceptWork(
                        new AcceptanceCommand.Accept(target(caller, projectId, workCode))));
    }

    @POST
    @Path("/rework")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response returnForRework(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            @PathParam("workCode") String workCode,
            Acceptance_schema.ReworkRequest request) {
        service.returnForRework(
                new AcceptanceCommand.Rework(
                        target(caller, projectId, workCode),
                        request == null ? null : request.remarks(),
                        request == null ? null : request.deadline()));
        return Response.noContent().build();
    }

    @POST
    @Path("/submit")
    @Consumes(MediaType.APPLICATION_JSON)
    public Acceptance_schema.SubmissionResponse submit(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            Acceptance_schema.Submission request) {
        return new Acceptance_schema.SubmissionResponse(
                service.submitForAcceptance(
                        new AcceptanceCommand.Submit(
                                target(caller, project, code),
                                request == null ? null : request.evidenceIds())));
    }

    private AcceptanceCommand.Target target(
            SecurityContext caller, long projectId, String workCode) {
        return new AcceptanceCommand.Target(
                caller.getUserPrincipal().getName(), projectId, workCode);
    }
}
