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

import ru.remkomstroy.schema.WorkJournal_schema;
import ru.remkomstroy.service.journal.WorkJournalService;

@Path("/work-journal/projects/{projectId}/works/{workCode}")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class WorkJournalApi {
    @Inject WorkJournalService service;

    @GET
    @Path("/journal")
    public WorkJournal_schema.JournalResponse journal(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code) {
        return HttpMapper.toResponse(
                service.view(caller.getUserPrincipal().getName(), project, code));
    }

    @POST
    @Path("/journal")
    public WorkJournal_schema.EntryCreatedResponse append(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            WorkJournal_schema.EntryRequest entry) {
        return new WorkJournal_schema.EntryCreatedResponse(
                service.append(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(entry)));
    }

    @POST
    @Path("/evidence")
    public WorkJournal_schema.EvidenceCreatedResponse upload(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            WorkJournal_schema.UploadRequest file) {
        return new WorkJournal_schema.EvidenceCreatedResponse(
                service.upload(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(file)));
    }

    @GET
    @Path("/evidence/{id}")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response download(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            @PathParam("id") long evidence,
            @QueryParam("version") Integer version) {
        return Response.ok(
                        service.download(
                                caller.getUserPrincipal().getName(),
                                project,
                                code,
                                evidence,
                                version))
                .header("Content-Disposition", "attachment")
                .build();
    }
}
