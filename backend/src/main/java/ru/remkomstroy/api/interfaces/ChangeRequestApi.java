package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.ChangeRequestHttp;

import java.util.List;

public interface ChangeRequestApi {
    String PATH = "/changes";

    @POST
    @Path("/projects/{projectId}/works/{workCode}")
    ChangeRequestHttp.ReportedResponse report(
            @Context SecurityContext caller,
            @PathParam("projectId") long project,
            @PathParam("workCode") String code,
            ChangeRequestHttp.DefectRequest defect);

    @GET
    @Path("/projects/{projectId}")
    List<ChangeRequestHttp.ChangeResponse> list(
            @Context SecurityContext caller, @PathParam("projectId") long project);

    @POST
    @Path("/{id}/review")
    void review(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequestHttp.DecisionRequest decision);

    @POST
    @Path("/{id}/clarify")
    void clarify(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequestHttp.DefectRequest clarification);

    @POST
    @Path("/{id}/publish")
    ChangeRequestHttp.PublishedResponse publish(
            @Context SecurityContext caller,
            @PathParam("id") long request,
            ChangeRequestHttp.PublishRequest change);
}
