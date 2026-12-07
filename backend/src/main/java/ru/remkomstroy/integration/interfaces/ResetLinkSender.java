package ru.remkomstroy.integration.interfaces;

public interface ResetLinkSender {
    void requireConfigured();

    void sendResetLink(String email, String token);
}
