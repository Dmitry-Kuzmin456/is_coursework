package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.MonitoringHttp;

import java.util.List;

public interface MonitoringApi {
    String PATH = "/monitoring";

    @GET
    @Path("/alerts")
    List<MonitoringHttp.AlertResponse> alerts(@Context SecurityContext caller);

    @POST
    @Path("/alerts/{id}/read")
    void markRead(@Context SecurityContext caller, @PathParam("id") long alert);

    @GET
    @Path("/projects/{id}/status")
    MonitoringHttp.StatusResponse status(
            @Context SecurityContext caller, @PathParam("id") long project);

    @GET
    @Path("/projects/{id}/completion")
    MonitoringHttp.CompletionResponse completion(
            @Context SecurityContext caller, @PathParam("id") long project);

    @POST
    @Path("/projects/{id}/works/{code}/warranty-claims")
    MonitoringHttp.ClaimResponse claim(
            @Context SecurityContext caller,
            @PathParam("id") long project,
            @PathParam("code") String code,
            MonitoringHttp.Claim claim);
}
