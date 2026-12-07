package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.TenderHttp;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface TenderApi {
    String PATH = "/tenders";

    @POST
    @Path("/projects/{projectId}")
    TenderHttp.TenderResponse create(
            @Context SecurityContext caller,
            @PathParam("projectId") long projectId,
            TenderHttp.CreateTenderRequest request);

    @GET
    @Path("/invitations")
    List<TenderHttp.InvitationResponse> invitations(@Context SecurityContext caller);

    @POST
    @Path("/{id}/invite")
    TenderHttp.InvitationsResponse invite(
            @Context SecurityContext caller, @PathParam("id") long tender);

    @POST
    @Path("/{id}/invitation")
    void respond(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            TenderHttp.InvitationRequest request);

    @POST
    @Path("/{id}/bids")
    TenderHttp.BidResponse bid(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            TenderHttp.OfferRequest offer);

    @POST
    @Path("/{id}/ranking")
    TenderHttp.RankingResponse rank(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            Map<String, BigDecimal> weights);

    @GET
    @Path("/{id}/bids/{bidId}/preview")
    TenderHttp.AwardResponse preview(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            @PathParam("bidId") long bid);

    @POST
    @Path("/{id}/winner")
    TenderHttp.AwardResponse winner(
            @Context SecurityContext caller,
            @PathParam("id") long tender,
            TenderHttp.Winner command);

    @POST
    @Path("/{id}/cancel")
    void cancel(@Context SecurityContext caller, @PathParam("id") long tender);

    @POST
    @Path("/{id}/refuse-award")
    TenderHttp.TenderResponse refuseAward(
            @Context SecurityContext caller, @PathParam("id") long tender);
}
