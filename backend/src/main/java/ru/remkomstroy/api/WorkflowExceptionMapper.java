package ru.remkomstroy.api;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import ru.remkomstroy.service.support.WorkflowException;

import java.util.Map;

@Provider
public class WorkflowExceptionMapper implements ExceptionMapper<WorkflowException> {
    @Override
    public Response toResponse(WorkflowException failure) {
        Response.Status status =
                switch (failure.kind()) {
                    case INVALID_INPUT -> Response.Status.BAD_REQUEST;
                    case UNAUTHENTICATED -> Response.Status.UNAUTHORIZED;
                    case UNAVAILABLE -> Response.Status.SERVICE_UNAVAILABLE;
                    case FORBIDDEN -> Response.Status.FORBIDDEN;
                    case NOT_FOUND -> Response.Status.NOT_FOUND;
                    case CONFLICT -> Response.Status.CONFLICT;
                };
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(Map.of("message", failure.getMessage()))
                .build();
    }
}
