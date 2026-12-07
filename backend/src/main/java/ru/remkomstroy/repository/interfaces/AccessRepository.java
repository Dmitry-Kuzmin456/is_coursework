package ru.remkomstroy.repository.interfaces;

import java.util.OptionalLong;

public interface AccessRepository {
    OptionalLong actorWithRole(String login, String role);

    boolean mayViewProject(String login, long projectId);

    OptionalLong activeContractor(long actorId);
}
