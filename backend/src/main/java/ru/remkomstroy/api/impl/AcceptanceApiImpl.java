package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.AcceptanceApi;
import ru.remkomstroy.api.dto.AcceptanceHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.AcceptanceService;
import ru.remkomstroy.service.model.AcceptanceCommand;

@Path(AcceptanceApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
public class AcceptanceApiImpl implements AcceptanceApi {
    @Inject AcceptanceService service;

    @Override
    public AcceptanceHttp.AcceptanceResponse acceptWork(
            SecurityContext caller, long projectId, String workCode) {
        return HttpMapper.toResponse(
                service.acceptWork(
                        new AcceptanceCommand.Accept(target(caller, projectId, workCode))));
    }

    @Override
    public Response returnForRework(
            SecurityContext caller,
            long projectId,
            String workCode,
            AcceptanceHttp.ReworkRequest request) {
        service.returnForRework(
                new AcceptanceCommand.Rework(
                        target(caller, projectId, workCode),
                        request == null ? null : request.remarks(),
                        request == null ? null : request.deadline()));
        return Response.noContent().build();
    }

    @Override
    public AcceptanceHttp.SubmissionResponse submit(
            SecurityContext caller, long project, String code, AcceptanceHttp.Submission request) {
        return new AcceptanceHttp.SubmissionResponse(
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
