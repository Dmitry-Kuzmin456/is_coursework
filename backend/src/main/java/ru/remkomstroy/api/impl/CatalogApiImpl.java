package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import ru.remkomstroy.api.interfaces.CatalogApi;
import ru.remkomstroy.api.dto.CatalogHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.CatalogService;
import ru.remkomstroy.service.support.Inputs;

import java.util.List;

@Path(CatalogApi.PATH)
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class CatalogApiImpl implements CatalogApi {

    @Inject CatalogService service;

    @Override
    public List<CatalogHttp.ItemResponse> facilities() {
        return service.facilities().stream().map(HttpMapper::toResponse).toList();
    }

    @Override
    public List<CatalogHttp.ElementResponse> elements(long facility) {
        return service.elements(facility).stream().map(HttpMapper::toResponse).toList();
    }

    @Override
    public List<CatalogHttp.ItemResponse> workTypes() {
        return service.workTypes().stream().map(HttpMapper::toResponse).toList();
    }

    @Override
    public List<CatalogHttp.ItemResponse> contractors() {
        return service.contractors().stream().map(HttpMapper::toResponse).toList();
    }

    @Override
    public CatalogHttp.CreatedResponse facility(
            SecurityContext caller, CatalogHttp.FacilityRequest command) {
        return new CatalogHttp.CreatedResponse(
                service.createFacility(
                        caller.getUserPrincipal().getName(), HttpMapper.toCommand(command)));
    }

    @Override
    public CatalogHttp.CreatedResponse element(
            SecurityContext caller, long facility, CatalogHttp.ElementRequest command) {
        return new CatalogHttp.CreatedResponse(
                service.addElement(
                        caller.getUserPrincipal().getName(),
                        facility,
                        HttpMapper.toCommand(command)));
    }

    @Override
    public CatalogHttp.CreatedResponse type(SecurityContext caller, CatalogHttp.Name command) {
        return new CatalogHttp.CreatedResponse(
                service.addWorkType(
                        caller.getUserPrincipal().getName(), Inputs.require(command).name()));
    }

    @Override
    public CatalogHttp.CreatedResponse contractor(
            SecurityContext caller, CatalogHttp.ContractorRequest command) {
        return new CatalogHttp.CreatedResponse(
                service.createContractor(
                        caller.getUserPrincipal().getName(), HttpMapper.toCommand(command)));
    }

    @Override
    public void updateContractor(
            SecurityContext caller, long contractor, CatalogHttp.ContractorRequest command) {
        service.updateContractor(
                caller.getUserPrincipal().getName(), contractor, HttpMapper.toCommand(command));
    }

    @Override
    public void role(SecurityContext caller, long user, String role) {
        service.grantRole(caller.getUserPrincipal().getName(), user, role);
    }

    @Override
    public void rule(SecurityContext caller, CatalogHttp.RuleRequest command) {
        service.saveRule(caller.getUserPrincipal().getName(), HttpMapper.toCommand(command));
    }
}
