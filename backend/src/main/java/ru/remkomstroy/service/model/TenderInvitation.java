package ru.remkomstroy.service.model;

import java.time.Instant;

public record TenderInvitation(
        long tenderId, String name, Instant deadline, String status, String reason) {}
