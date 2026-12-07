package ru.remkomstroy.api;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;

import ru.remkomstroy.service.interfaces.AuthService;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthFilter implements ContainerRequestFilter {
    @Context ResourceInfo resource;
    @Inject AuthService auth;

    @Override
    public void filter(ContainerRequestContext request) {
        if (resource.getResourceMethod().isAnnotationPresent(PublicEndpoint.class)) {
            return;
        }
        String header = request.getHeaderString(HttpHeaders.AUTHORIZATION);
        String scheme = "Bearer";
        Optional<String> login = Optional.empty();
        if (header != null && header.startsWith("Bearer ")) {
            login = auth.fromBearer(header.substring(7));
        } else if (header != null
                && header.startsWith("Basic ")
                && Boolean.parseBoolean(System.getenv("REMKOMSTROY_DEMO_BASIC"))) {
            scheme = SecurityContext.BASIC_AUTH;
            login = basic(header.substring(6));
        }
        if (login.isEmpty()) {
            request.abortWith(
                    Response.status(401)
                            .type(MediaType.APPLICATION_JSON_TYPE)
                            .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                            .entity(Map.of("message", "Войдите в систему"))
                            .build());
            return;
        }
        boolean secure = request.getSecurityContext().isSecure();
        String mechanism = scheme;
        String username = login.get();
        Principal principal = () -> username;
        request.setSecurityContext(
                new SecurityContext() {
                    @Override
                    public Principal getUserPrincipal() {
                        return principal;
                    }

                    @Override
                    public boolean isUserInRole(String role) {
                        return false;
                    }

                    @Override
                    public boolean isSecure() {
                        return secure;
                    }

                    @Override
                    public String getAuthenticationScheme() {
                        return mechanism;
                    }
                });
    }

    private Optional<String> basic(String token) {
        if (token.length() > 800) {
            return Optional.empty();
        }
        try {
            String value = new String(Base64.getDecoder().decode(token), StandardCharsets.UTF_8);
            int separator = value.indexOf(':');
            if (separator < 0) {
                return Optional.empty();
            }
            return auth.fromBasic(value.substring(0, separator), value.substring(separator + 1));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
