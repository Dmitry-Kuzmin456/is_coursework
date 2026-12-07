package ru.remkomstroy.schema;

public final class Auth_schema {
    private Auth_schema() {}

    public record RegistrationRequest(String fullName, String email, String password) {}

    public record SessionResponse(String accessToken, String tokenType, int idleTimeoutSeconds) {}

    public record Login(String email, String password) {}

    public record ResetRequest(String email) {}

    public record Reset(String token, String password) {}

    public record RegistrationResponse(long userId) {}
}
