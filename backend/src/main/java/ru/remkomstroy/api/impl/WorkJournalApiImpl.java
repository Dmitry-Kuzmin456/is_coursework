package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.WorkJournalApi;
import ru.remkomstroy.api.dto.WorkJournalHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.WorkJournalService;

@Path(WorkJournalApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class WorkJournalApiImpl implements WorkJournalApi {
    @Inject WorkJournalService service;

    @Override
    public WorkJournalHttp.JournalResponse journal(
            SecurityContext caller, long project, String code) {
        return HttpMapper.toResponse(
                service.view(caller.getUserPrincipal().getName(), project, code));
    }

    @Override
    public WorkJournalHttp.EntryCreatedResponse append(
            SecurityContext caller, long project, String code, WorkJournalHttp.EntryRequest entry) {
        return new WorkJournalHttp.EntryCreatedResponse(
                service.append(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(entry)));
    }

    @Override
    public WorkJournalHttp.EvidenceCreatedResponse upload(
            SecurityContext caller, long project, String code, WorkJournalHttp.UploadRequest file) {
        return new WorkJournalHttp.EvidenceCreatedResponse(
                service.upload(
                        caller.getUserPrincipal().getName(),
                        project,
                        code,
                        HttpMapper.toCommand(file)));
    }

    @Override
    public Response download(
            SecurityContext caller, long project, String code, long evidence, Integer version) {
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
