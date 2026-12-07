package ru.remkomstroy.api;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.schema.Catalog_schema;
import ru.remkomstroy.service.catalog.CatalogService;
import ru.remkomstroy.service.validation.Inputs;

import java.util.List;

@Path("/catalog")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class CatalogApi {

    @Inject CatalogService service;

    @GET
    @Path("/facilities")
    public List<Catalog_schema.ItemResponse> facilities() {
        return service.facilities().stream().map(HttpMapper::toResponse).toList();
    }

    @GET
    @Path("/facilities/{id}/elements")
    public List<Catalog_schema.ElementResponse> elements(@PathParam("id") long facility) {
        return service.elements(facility).stream().map(HttpMapper::toResponse).toList();
    }

    @GET
    @Path("/work-types")
    public List<Catalog_schema.ItemResponse> workTypes() {
        return service.workTypes().stream().map(HttpMapper::toResponse).toList();
    }

    @GET
    @Path("/contractors")
    public List<Catalog_schema.ItemResponse> contractors() {
        return service.contractors().stream().map(HttpMapper::toResponse).toList();
    }

    @POST
    @Path("/facilities")
    public Catalog_schema.CreatedResponse facility(
            @Context SecurityContext caller, Catalog_schema.FacilityRequest command) {
        return new Catalog_schema.CreatedResponse(
                service.createFacility(
                        caller.getUserPrincipal().getName(), HttpMapper.toCommand(command)));
    }

    @POST
    @Path("/facilities/{id}/elements")
    public Catalog_schema.CreatedResponse element(
            @Context SecurityContext caller,
            @PathParam("id") long facility,
            Catalog_schema.ElementRequest command) {
        return new Catalog_schema.CreatedResponse(
                service.addElement(
                        caller.getUserPrincipal().getName(),
                        facility,
                        HttpMapper.toCommand(command)));
    }

    @POST
    @Path("/work-types")
    public Catalog_schema.CreatedResponse type(
            @Context SecurityContext caller, Catalog_schema.Name command) {
        return new Catalog_schema.CreatedResponse(
                service.addWorkType(
                        caller.getUserPrincipal().getName(), Inputs.require(command).name()));
    }

    @POST
    @Path("/contractors")
    public Catalog_schema.CreatedResponse contractor(
            @Context SecurityContext caller, Catalog_schema.ContractorRequest command) {
        return new Catalog_schema.CreatedResponse(
                service.createContractor(
                        caller.getUserPrincipal().getName(), HttpMapper.toCommand(command)));
    }

    @PUT
    @Path("/contractors/{id}")
    public void updateContractor(
            @Context SecurityContext caller,
            @PathParam("id") long contractor,
            Catalog_schema.ContractorRequest command) {
        service.updateContractor(
                caller.getUserPrincipal().getName(), contractor, HttpMapper.toCommand(command));
    }

    @PUT
    @Path("/users/{id}/roles/{role}")
    public void role(
            @Context SecurityContext caller,
            @PathParam("id") long user,
            @PathParam("role") String role) {
        service.grantRole(caller.getUserPrincipal().getName(), user, role);
    }

    @PUT
    @Path("/work-type-rules")
    public void rule(@Context SecurityContext caller, Catalog_schema.RuleRequest command) {
        service.saveRule(caller.getUserPrincipal().getName(), HttpMapper.toCommand(command));
    }
}
