package ru.remkomstroy.service.interfaces;

import ru.remkomstroy.repository.interfaces.RepairRepository;

public interface AccessService {
    long requireActor(String login, String role);

    long requireContractor(long actorId);

    void requireProjectViewer(String login, long projectId);

    long requireWorkOwner(String login, RepairRepository.Work work);
}
