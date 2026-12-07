package ru.remkomstroy.service.model;

import java.math.BigDecimal;

public record ChangeRequestView(
        long id,
        long projectId,
        long sourceWorkId,
        String workCode,
        long elementId,
        long authorId,
        String description,
        String status,
        String explanation,
        BigDecimal proposedVolume,
        boolean blocksSourceWork,
        Long expertId) {}
