package ru.remkomstroy.repository.interfaces;

import java.util.Optional;

public interface CredentialRepository {
    record Credentials(long userId, String email, String passwordHash) {}

    Optional<Credentials> find(String email);

    boolean profileExists(String email);

    long register(String name, String email, String hash);

    boolean createSession(Credentials credentials, byte[] digest);

    Optional<String> touchSession(byte[] digest);

    void endSession(byte[] digest);

    boolean createReset(long user, byte[] digest);

    Optional<Long> resetPassword(byte[] digest, String hash);
}
