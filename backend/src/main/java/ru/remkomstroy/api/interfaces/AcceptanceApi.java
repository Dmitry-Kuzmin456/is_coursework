package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.AcceptanceHttp;

public interface AcceptanceApi {
    String PATH = "/projects/{projectId}/works/{workCode}";

    @POST
    @Path("/accept")
    AcceptanceHttp.AcceptanceResponse acceptWork(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            @PathParam("workCode") String workCode);

    @POST
    @Path("/rework")
    @Consumes(MediaType.APPLICATION_JSON)
    Response returnForRework(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            @PathParam("workCode") String workCode,
            AcceptanceHttp.ReworkRequest request);

    @POST
    @Path("/submit")
    @Consumes(MediaType.APPLICATION_JSON)
    AcceptanceHttp.SubmissionResponse submit(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            AcceptanceHttp.Submission request);
}
