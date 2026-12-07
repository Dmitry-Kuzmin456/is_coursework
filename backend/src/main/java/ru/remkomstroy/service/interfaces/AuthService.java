package ru.remkomstroy.service.interfaces;

import java.util.Optional;

public interface AuthService {
    record Registration(String fullName, String email, String password) {}

    record Session(String accessToken, String tokenType, int idleTimeoutSeconds) {}

    long register(Registration request);

    Session signIn(String email, String password);

    Optional<String> fromBasic(String login, String password);

    Optional<String> fromBearer(String value);

    void signOut(String value);

    void requestPasswordReset(String value);

    void resetPassword(String token, String password);
}
