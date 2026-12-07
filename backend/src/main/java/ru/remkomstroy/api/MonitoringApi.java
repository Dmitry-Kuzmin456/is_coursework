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

import ru.remkomstroy.schema.Monitoring_schema;
import ru.remkomstroy.service.monitoring.MonitoringService;
import ru.remkomstroy.service.validation.Inputs;

import java.util.List;

@Path("/monitoring")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MonitoringApi {

    @Inject MonitoringService service;

    @GET
    @Path("/alerts")
    public List<Monitoring_schema.AlertResponse> alerts(@Context SecurityContext caller) {
        return service.alerts(caller.getUserPrincipal().getName()).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @POST
    @Path("/alerts/{id}/read")
    public void markRead(@Context SecurityContext caller, @PathParam("id") long alert) {
        service.markRead(caller.getUserPrincipal().getName(), alert);
    }

    @GET
    @Path("/projects/{id}/status")
    public Monitoring_schema.StatusResponse status(
            @Context SecurityContext caller, @PathParam("id") long project) {
        return HttpMapper.toResponse(service.status(caller.getUserPrincipal().getName(), project));
    }

    @GET
    @Path("/projects/{id}/completion")
    public Monitoring_schema.CompletionResponse completion(
            @Context SecurityContext caller, @PathParam("id") long project) {
        return HttpMapper.toResponse(
                service.completion(caller.getUserPrincipal().getName(), project));
    }

    @POST
    @Path("/projects/{id}/works/{code}/warranty-claims")
    public Monitoring_schema.ClaimResponse claim(
            @Context SecurityContext caller,
            @PathParam("id") long project,
            @PathParam("code") String code,
            Monitoring_schema.Claim claim) {
        return new Monitoring_schema.ClaimResponse(
                service.fileClaim(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        Inputs.require(claim).description()));
    }
}
