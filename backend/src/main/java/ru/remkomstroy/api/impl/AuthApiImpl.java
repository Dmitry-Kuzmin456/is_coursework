package ru.remkomstroy.api.impl;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import ru.remkomstroy.api.PublicEndpoint;
import ru.remkomstroy.api.interfaces.AuthApi;
import ru.remkomstroy.api.dto.AuthHttp;
import ru.remkomstroy.api.mapper.HttpMapper;
import ru.remkomstroy.service.interfaces.AuthService;
import ru.remkomstroy.service.support.Inputs;

@Path(AuthApi.PATH)
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthApiImpl implements AuthApi {

    @Inject AuthService service;

    @PublicEndpoint
    @Override
    public Response register(AuthHttp.RegistrationRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(
                        new AuthHttp.RegistrationResponse(
                                service.register(HttpMapper.toCommand(request))))
                .build();
    }

    @PublicEndpoint
    @Override
    public AuthHttp.SessionResponse signIn(AuthHttp.Login request) {
        return HttpMapper.toResponse(
                service.signIn(Inputs.require(request).email(), request.password()));
    }

    @PublicEndpoint
    @Override
    public void requestReset(AuthHttp.ResetRequest request) {
        service.requestPasswordReset(Inputs.require(request).email());
    }

    @PublicEndpoint
    @Override
    public void reset(AuthHttp.Reset request) {
        service.resetPassword(Inputs.require(request).token(), request.password());
    }

    @Override
    public void signOut(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            service.signOut(authorization.substring(7));
        }
    }
}
