package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.TenderApi;
import ru.remkomstroy.api.dto.TenderHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.TenderService;
import ru.remkomstroy.service.support.Inputs;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Path(TenderApi.PATH)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TenderApiImpl implements TenderApi {

    @Inject TenderService service;

    @Override
    public TenderHttp.TenderResponse create(
            SecurityContext caller, long projectId, TenderHttp.CreateTenderRequest request) {
        return HttpMapper.toResponse(
                service.createTender(
                        caller.getUserPrincipal().getName(),
                        projectId,
                        HttpMapper.toCommand(request)));
    }

    @Override
    public List<TenderHttp.InvitationResponse> invitations(SecurityContext caller) {
        return service.invitations(caller.getUserPrincipal().getName()).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @Override
    public TenderHttp.InvitationsResponse invite(SecurityContext caller, long tender) {
        return new TenderHttp.InvitationsResponse(
                service.inviteEligibleContractors(caller.getUserPrincipal().getName(), tender));
    }

    @Override
    public void respond(SecurityContext caller, long tender, TenderHttp.InvitationRequest request) {
        service.respond(caller.getUserPrincipal().getName(), tender, HttpMapper.toCommand(request));
    }

    @Override
    public TenderHttp.BidResponse bid(
            SecurityContext caller, long tender, TenderHttp.OfferRequest offer) {
        return new TenderHttp.BidResponse(
                service.submitBid(
                        caller.getUserPrincipal().getName(), tender, HttpMapper.toCommand(offer)));
    }

    @Override
    public TenderHttp.RankingResponse rank(
            SecurityContext caller, long tender, Map<String, BigDecimal> weights) {
        return HttpMapper.toResponse(
                service.rankBids(caller.getUserPrincipal().getName(), tender, weights));
    }

    @Override
    public TenderHttp.AwardResponse preview(SecurityContext caller, long tender, long bid) {
        return HttpMapper.toResponse(
                service.previewAward(caller.getUserPrincipal().getName(), tender, bid));
    }

    @Override
    public TenderHttp.AwardResponse winner(
            SecurityContext caller, long tender, TenderHttp.Winner command) {
        return HttpMapper.toResponse(
                service.selectWinner(
                        caller.getUserPrincipal().getName(),
                        tender,
                        Inputs.id(Inputs.require(command).bidId()),
                        command.justification()));
    }

    @Override
    public void cancel(SecurityContext caller, long tender) {
        service.cancelTender(caller.getUserPrincipal().getName(), tender);
    }

    @Override
    public TenderHttp.TenderResponse refuseAward(SecurityContext caller, long tender) {
        return HttpMapper.toResponse(
                service.refuseAward(caller.getUserPrincipal().getName(), tender));
    }
}
