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

import ru.remkomstroy.schema.Tender_schema;
import ru.remkomstroy.service.tender.TenderService;
import ru.remkomstroy.service.validation.Inputs;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Path("/tenders")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TenderApi {

    @Inject TenderService service;

    @POST
    @Path("/projects/{projectId}")
    public Tender_schema.TenderResponse create(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            Tender_schema.CreateTenderRequest request) {
        return HttpMapper.toResponse(
                service.createTender(
                        caller.getUserPrincipal().getName(),
                        projectId,
                        HttpMapper.toCommand(request)));
    }

    @GET
    @Path("/invitations")
    public List<Tender_schema.InvitationResponse> invitations(@Context SecurityContext caller) {
        return service.invitations(caller.getUserPrincipal().getName()).stream()
                .map(HttpMapper::toResponse)
                .toList();
    }

    @POST
    @Path("/{id}/invite")
    public Tender_schema.InvitationsResponse invite(
            @Context SecurityContext caller, @PathParam("id") long tender) {
        return new Tender_schema.InvitationsResponse(
                service.inviteEligibleContractors(caller.getUserPrincipal().getName(), tender));
    }

    @POST
    @Path("/{id}/invitation")
    public void respond(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            Tender_schema.InvitationRequest request) {
        service.respond(caller.getUserPrincipal().getName(), tender, HttpMapper.toCommand(request));
    }

    @POST
    @Path("/{id}/bids")
    public Tender_schema.BidResponse bid(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            Tender_schema.OfferRequest offer) {
        return new Tender_schema.BidResponse(
                service.submitBid(
                        caller.getUserPrincipal().getName(), tender, HttpMapper.toCommand(offer)));
    }

    @POST
    @Path("/{id}/ranking")
    public Tender_schema.RankingResponse rank(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            Map<String, BigDecimal> weights) {
        return HttpMapper.toResponse(
                service.rankBids(caller.getUserPrincipal().getName(), tender, weights));
    }

    @GET
    @Path("/{id}/bids/{bidId}/preview")
    public Tender_schema.AwardResponse preview(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            @PathParam("bidId") long bid) {
        return HttpMapper.toResponse(
                service.previewAward(caller.getUserPrincipal().getName(), tender, bid));
    }

    @POST
    @Path("/{id}/winner")
    public Tender_schema.AwardResponse winner(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            Tender_schema.Winner command) {
        return HttpMapper.toResponse(
                service.selectWinner(
                        caller.getUserPrincipal().getName(),
                        tender,
                        Inputs.id(Inputs.require(command).bidId()),
                        command.justification()));
    }

    @POST
    @Path("/{id}/cancel")
    public void cancel(@Context SecurityContext caller, @PathParam("id") long tender) {
        service.cancelTender(caller.getUserPrincipal().getName(), tender);
    }

    @POST
    @Path("/{id}/refuse-award")
    public Tender_schema.TenderResponse refuseAward(
            @Context SecurityContext caller, @PathParam("id") long tender) {
        return HttpMapper.toResponse(
                service.refuseAward(caller.getUserPrincipal().getName(), tender));
    }
}
