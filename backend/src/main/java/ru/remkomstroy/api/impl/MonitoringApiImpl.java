package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.MonitoringApi;
import ru.remkomstroy.api.dto.MonitoringHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.MonitoringService;
import ru.remkomstroy.service.support.Inputs;

import java.util.List;

@Path(MonitoringApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MonitoringApiImpl implements MonitoringApi {

    @Inject MonitoringService service;

    @Override
    public List<MonitoringHttp.AlertResponse> alerts(SecurityContext caller) {
        return service.alerts(caller.getUserPrincipal().getName()).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @Override
    public void markRead(SecurityContext caller, long alert) {
        service.markRead(caller.getUserPrincipal().getName(), alert);
    }

    @Override
    public MonitoringHttp.StatusResponse status(SecurityContext caller, long project) {
        return HttpMapper.toResponse(service.status(caller.getUserPrincipal().getName(), project));
    }

    @Override
    public MonitoringHttp.CompletionResponse completion(SecurityContext caller, long project) {
        return HttpMapper.toResponse(
                service.completion(caller.getUserPrincipal().getName(), project));
    }

    @Override
    public MonitoringHttp.ClaimResponse claim(
            SecurityContext caller, long project, String code, MonitoringHttp.Claim claim) {
        return new MonitoringHttp.ClaimResponse(
                service.fileClaim(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        Inputs.require(claim).description()));
    }
}
