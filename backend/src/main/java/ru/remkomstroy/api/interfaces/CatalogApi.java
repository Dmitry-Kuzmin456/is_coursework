package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.dto.CatalogHttp;

import java.util.List;

public interface CatalogApi {
    String PATH = "/catalog";

    @GET
    @Path("/facilities")
    List<CatalogHttp.ItemResponse> facilities();

    @GET
    @Path("/facilities/{id}/elements")
    List<CatalogHttp.ElementResponse> elements(@PathParam("id") long facility);

    @GET
    @Path("/work-types")
    List<CatalogHttp.ItemResponse> workTypes();

    @GET
    @Path("/contractors")
    List<CatalogHttp.ItemResponse> contractors();

    @POST
    @Path("/facilities")
    CatalogHttp.CreatedResponse facility(
            @Context SecurityContext caller, CatalogHttp.FacilityRequest command);

    @POST
    @Path("/facilities/{id}/elements")
    CatalogHttp.CreatedResponse element(
            @Context SecurityContext caller,
            @PathParam("id") long facility,
            CatalogHttp.ElementRequest command);

    @POST
    @Path("/work-types")
    CatalogHttp.CreatedResponse type(@Context SecurityContext caller, CatalogHttp.Name command);

    @POST
    @Path("/contractors")
    CatalogHttp.CreatedResponse contractor(
            @Context SecurityContext caller, CatalogHttp.ContractorRequest command);

    @PUT
    @Path("/contractors/{id}")
    void updateContractor(
            @Context SecurityContext caller,
            @PathParam("id") long contractor,
            CatalogHttp.ContractorRequest command);

    @PUT
    @Path("/users/{id}/roles/{role}")
    void role(
            @Context SecurityContext caller,
            @PathParam("id") long user,
            @PathParam("role") String role);

    @PUT
    @Path("/work-type-rules")
    void rule(@Context SecurityContext caller, CatalogHttp.RuleRequest command);
}
