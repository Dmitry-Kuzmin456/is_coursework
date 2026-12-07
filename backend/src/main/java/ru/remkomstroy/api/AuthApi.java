package ru.remkomstroy.api;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import ru.remkomstroy.schema.Auth_schema;
import ru.remkomstroy.service.auth.AuthService;
import ru.remkomstroy.service.validation.Inputs;

@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthApi {

    @Inject AuthService service;

    @PublicEndpoint
    @POST
    @Path("/register")
    public Response register(Auth_schema.RegistrationRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(
                        new Auth_schema.RegistrationResponse(
                                service.register(HttpMapper.toCommand(request))))
                .build();
    }

    @PublicEndpoint
    @POST
    @Path("/sign-in")
    public Auth_schema.SessionResponse signIn(Auth_schema.Login request) {
        return HttpMapper.toResponse(
                service.signIn(Inputs.require(request).email(), request.password()));
    }

    @PublicEndpoint
    @POST
    @Path("/password-reset/request")
    public void requestReset(Auth_schema.ResetRequest request) {
        service.requestPasswordReset(Inputs.require(request).email());
    }

    @PublicEndpoint
    @POST
    @Path("/password-reset")
    public void reset(Auth_schema.Reset request) {
        service.resetPassword(Inputs.require(request).token(), request.password());
    }

    @POST
    @Path("/sign-out")
    public void signOut(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            service.signOut(authorization.substring(7));
        }
    }
}
