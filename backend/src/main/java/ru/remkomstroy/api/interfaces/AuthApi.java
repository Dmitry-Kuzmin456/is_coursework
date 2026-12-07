package ru.remkomstroy.api.interfaces;

import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

import ru.remkomstroy.api.PublicEndpoint;
import ru.remkomstroy.api.dto.AuthHttp;

public interface AuthApi {
    String PATH = "/auth";

    @PublicEndpoint
    @POST
    @Path("/register")
    Response register(AuthHttp.RegistrationRequest request);

    @PublicEndpoint
    @POST
    @Path("/sign-in")
    AuthHttp.SessionResponse signIn(AuthHttp.Login request);

    @PublicEndpoint
    @POST
    @Path("/password-reset/request")
    void requestReset(AuthHttp.ResetRequest request);

    @PublicEndpoint
    @POST
    @Path("/password-reset")
    void reset(AuthHttp.Reset request);

    @POST
    @Path("/sign-out")
    void signOut(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization);
}
