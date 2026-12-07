package ru.remkomstroy.api.interfaces;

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

import ru.remkomstroy.api.dto.WorkJournalHttp;

public interface WorkJournalApi {
    String PATH = "/work-journal/projects/{projectId}/works/{workCode}";

    @GET
    @Path("/journal")
    WorkJournalHttp.JournalResponse journal(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code);

    @POST
    @Path("/journal")
    WorkJournalHttp.EntryCreatedResponse append(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            WorkJournalHttp.EntryRequest entry);

    @POST
    @Path("/evidence")
    WorkJournalHttp.EvidenceCreatedResponse upload(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            WorkJournalHttp.UploadRequest file);

    @GET
    @Path("/evidence/{id}")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    Response download(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            @PathParam("id") long evidence,
            @QueryParam("version") Integer version);
}
