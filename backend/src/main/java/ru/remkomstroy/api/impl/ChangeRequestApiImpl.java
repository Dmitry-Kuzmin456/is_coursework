package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.ChangeRequestApi;
import ru.remkomstroy.api.dto.ChangeRequestHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.ChangeRequestService;

import java.util.List;

@Path(ChangeRequestApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChangeRequestApiImpl implements ChangeRequestApi {
    @Inject ChangeRequestService service;

    @Override
    public ChangeRequestHttp.ReportedResponse report(
            SecurityContext caller,
            long project,
            String code,
            ChangeRequestHttp.DefectRequest defect) {
        return new ChangeRequestHttp.ReportedResponse(
                service.reportDefect(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(defect)));
    }

    @Override
    public List<ChangeRequestHttp.ChangeResponse> list(SecurityContext caller, long project) {
        return service.list(caller.getUserPrincipal().getName(), project).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @Override
    public void review(
            SecurityContext caller, long request, ChangeRequestHttp.DecisionRequest decision) {
        service.review(
                caller.getUserPrincipal().getName(), request, HttpMapper.toCommand(decision));
    }

    @Override
    public void clarify(
            SecurityContext caller, long request, ChangeRequestHttp.DefectRequest clarification) {
        service.resubmit(
                caller.getUserPrincipal().getName(), request, HttpMapper.toCommand(clarification));
    }

    @Override
    public ChangeRequestHttp.PublishedResponse publish(
            SecurityContext caller, long request, ChangeRequestHttp.PublishRequest change) {
        return HttpMapper.toResponse(
                service.publishChange(
                        caller.getUserPrincipal().getName(),
                        request,
                        HttpMapper.toCommand(change)));
    }
}
