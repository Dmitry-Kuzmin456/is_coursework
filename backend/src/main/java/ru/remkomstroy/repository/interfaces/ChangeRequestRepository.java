package ru.remkomstroy.repository.interfaces;

import java.math.BigDecimal;
import java.util.List;

public interface ChangeRequestRepository {

    record ChangeRow(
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

    long insert(
            long work,
            long element,
            long actor,
            String description,
            BigDecimal volume,
            boolean blocks);

    ChangeRow find(long id);

    List<ChangeRow> list(long project);

    void attach(long request, long work, long evidence);

    void review(long request, long expert, String decision, String explanation);

    void resubmit(long request, String description, BigDecimal volume, boolean blocks);

    void done(long request);
}
