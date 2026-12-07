package ru.remkomstroy.service.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.INVALID_INPUT;
import static ru.remkomstroy.service.support.WorkflowException.Kind.UNAUTHENTICATED;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.transaction.Transactional;

import ru.remkomstroy.integration.interfaces.ResetLinkSender;
import ru.remkomstroy.repository.interfaces.CredentialRepository;
import ru.remkomstroy.service.interfaces.AuthService;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.PasswordHasher;
import ru.remkomstroy.service.support.WorkflowException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class AuthServiceImpl implements AuthService {

    @Inject CredentialRepository credentials;
    @Inject PasswordHasher passwords;
    @Inject ResetLinkSender mail;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    @Override
    public long register(Registration request) {
        Inputs.require(request);
        String email = email(request.email());
        String name = Inputs.text(request.fullName(), 200);
        if (credentials.profileExists(email)) {
            throw new WorkflowException(CONFLICT, "Учётная запись с таким адресом уже существует");
        }
        return credentials.register(name, email, passwords.hash(newPassword(request.password())));
    }

    @Transactional
    @Override
    public Session signIn(String email, String password) {
        var account =
                authenticate(email, password)
                        .orElseThrow(
                                () ->
                                        new WorkflowException(
                                                UNAUTHENTICATED, "Неверный логин или пароль"));
        String token = token();
        if (!credentials.createSession(account, digest(token))) {
            throw new WorkflowException(UNAUTHENTICATED, "Повторите вход с действующим паролем");
        }
        return new Session(token, "Bearer", 1800);
    }

    @Transactional
    @Override
    public Optional<String> fromBasic(String login, String password) {
        return authenticate(login, password).map(CredentialRepository.Credentials::email);
    }

    @Transactional
    @Override
    public Optional<String> fromBearer(String value) {
        return validToken(value) ? credentials.touchSession(digest(value)) : Optional.empty();
    }

    @Transactional
    @Override
    public void signOut(String value) {
        if (validToken(value)) {
            credentials.endSession(digest(value));
        }
    }

    @Transactional
    @Override
    public void requestPasswordReset(String value) {
        String email = email(value);
        mail.requireConfigured();
        credentials
                .find(email)
                .ifPresent(
                        user -> {
                            String token = token();
                            if (credentials.createReset(user.userId(), digest(token))) {
                                mail.sendResetLink(email, token);
                            }
                        });
    }

    @Transactional
    @Override
    public void resetPassword(String token, String password) {
        if (!validToken(token)) {
            throw new WorkflowException(INVALID_INPUT, "Код восстановления недействителен");
        }
        if (credentials
                .resetPassword(digest(token), passwords.hash(newPassword(password)))
                .isEmpty()) {
            throw new WorkflowException(
                    INVALID_INPUT, "Код восстановления недействителен или просрочен");
        }
    }

    private Optional<CredentialRepository.Credentials> authenticate(String value, String password) {
        if (password == null || password.length() > 256 || value == null || value.length() > 254) {
            return Optional.empty();
        }
        var account = credentials.find(value.strip().toLowerCase(Locale.ROOT));
        return passwords.verify(
                        password,
                        account.map(CredentialRepository.Credentials::passwordHash).orElse(null))
                ? account
                : Optional.empty();
    }

    private String email(String value) {
        String email = Inputs.text(value, 254).toLowerCase(Locale.ROOT);
        try {
            InternetAddress parsed = new InternetAddress(email, true);
            parsed.validate();
            if (!parsed.getAddress().equals(email)) {
                throw new AddressException();
            }
            return email;
        } catch (AddressException ex) {
            throw new WorkflowException(
                    INVALID_INPUT, "Укажите корректный адрес электронной почты");
        }
    }

    private String newPassword(String password) {
        if (password == null
                || password.length() < 12
                || password.length() > 256
                || password.isBlank()) {
            throw new WorkflowException(
                    INVALID_INPUT, "Пароль должен содержать от 12 до 256 символов");
        }
        return password;
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean validToken(String value) {
        return value != null && value.matches("[a-zA-Z0-9_-]{43}");
    }

    private byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 недоступен", ex);
        }
    }
}
