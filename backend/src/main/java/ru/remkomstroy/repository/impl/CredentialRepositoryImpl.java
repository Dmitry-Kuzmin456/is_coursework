package ru.remkomstroy.repository.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.CONFLICT;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;

import ru.remkomstroy.repository.interfaces.CredentialRepository;
import ru.remkomstroy.service.support.WorkflowException;

import java.sql.SQLException;
import java.util.Optional;

@ApplicationScoped
public class CredentialRepositoryImpl implements CredentialRepository {

    @Inject SqlQueries db;

    @Override
    public Optional<Credentials> find(String email) {
        return db
                .rows(
                        """
                        SELECT u.id,u.email,c.password_hash FROM s466402.c_user_credentials c
                        JOIN s466402.c_app_users u ON u.id=c.user_id WHERE c.login_email=?1
                        """,
                        email)
                .stream()
                .findFirst()
                .map(
                        row ->
                                new Credentials(
                                        ((Number) row[0]).longValue(),
                                        (String) row[1],
                                        (String) row[2]));
    }

    @Override
    public boolean profileExists(String email) {
        return db.number(
                        "SELECT count(*) FROM s466402.c_app_users WHERE lower(btrim(email))=?1",
                        email)
                > 0;
    }

    @Override
    public long register(String name, String email, String hash) {
        long id =
                db.number(
                        """
                        INSERT INTO s466402.c_app_users(full_name,email) VALUES (?1,?2) RETURNING id
                        """,
                        name,
                        email);
        try {
            db.update(
                    """
                    INSERT INTO s466402.c_user_credentials(user_id,login_email,password_hash) VALUES (?1,?2,?3)
                    """,
                    id,
                    email,
                    hash);
        } catch (PersistenceException failure) {
            if (isUniqueViolation(failure)) {
                throw new WorkflowException(
                        CONFLICT, "Учётная запись с таким адресом уже существует");
            }
            throw failure;
        }
        return id;
    }

    @Override
    public boolean createSession(Credentials credentials, byte[] digest) {
        return db.update(
                        """
                        INSERT INTO s466402.c_auth_sessions(token_digest,user_id)
                        SELECT ?1,user_id FROM s466402.c_user_credentials WHERE user_id=?2 AND password_hash=?3 FOR UPDATE
                        """,
                        digest,
                        credentials.userId(),
                        credentials.passwordHash())
                == 1;
    }

    @Override
    public Optional<String> touchSession(byte[] digest) {
        return db
                .values(
                        """
                        UPDATE s466402.c_auth_sessions s SET last_used_at=CURRENT_TIMESTAMP
                        FROM s466402.c_app_users u WHERE s.user_id=u.id AND s.token_digest=?1
                          AND s.last_used_at>CURRENT_TIMESTAMP-INTERVAL '30 minutes'
                        RETURNING u.email
                        """,
                        digest)
                .stream()
                .findFirst()
                .map(String.class::cast);
    }

    @Override
    public void endSession(byte[] digest) {
        db.update("DELETE FROM s466402.c_auth_sessions WHERE token_digest=?1", digest);
    }

    @Override
    public boolean createReset(long user, byte[] digest) {
        db.values(
                "SELECT user_id FROM s466402.c_user_credentials WHERE user_id=?1 FOR UPDATE", user);
        return db.update(
                        """
                        INSERT INTO s466402.c_password_reset_tokens(token_digest,user_id,expires_at)
                        SELECT ?1,?2,CURRENT_TIMESTAMP+INTERVAL '20 minutes'
                        WHERE NOT EXISTS (
                            SELECT 1 FROM s466402.c_password_reset_tokens
                            WHERE user_id=?2 AND issued_at>CURRENT_TIMESTAMP-INTERVAL '2 minutes'
                        )
                        """,
                        digest,
                        user)
                == 1;
    }

    @Override
    public Optional<Long> resetPassword(byte[] digest, String hash) {
        var users =
                db.values(
                        """
                        SELECT c.user_id FROM s466402.c_user_credentials c
                        JOIN s466402.c_password_reset_tokens t ON t.user_id=c.user_id
                        WHERE token_digest=?1 FOR UPDATE OF c
                        """,
                        digest);
        if (users.isEmpty()) {
            return Optional.empty();
        }
        long user = ((Number) users.getFirst()).longValue();
        if (db.update(
                        """
                        UPDATE s466402.c_password_reset_tokens SET used_at=CURRENT_TIMESTAMP
                        WHERE token_digest=?1 AND used_at IS NULL AND expires_at>CURRENT_TIMESTAMP
                        """,
                        digest)
                != 1) {
            return Optional.empty();
        }
        db.update(
                """
                UPDATE s466402.c_user_credentials SET password_hash=?2,password_changed_at=CURRENT_TIMESTAMP
                WHERE user_id=?1
                """,
                user,
                hash);
        db.update("DELETE FROM s466402.c_auth_sessions WHERE user_id=?1", user);
        db.update(
                """
                DELETE FROM s466402.c_password_reset_tokens WHERE user_id=?1 AND token_digest<>?2
                """,
                user,
                digest);
        return Optional.of(user);
    }

    private boolean isUniqueViolation(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
