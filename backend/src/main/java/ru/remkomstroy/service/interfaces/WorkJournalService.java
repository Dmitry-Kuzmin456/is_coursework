package ru.remkomstroy.service.interfaces;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface WorkJournalService {
    record Entry(
            LocalDate performedOn,
            String description,
            BigDecimal completedVolume,
            String materials) {}

    record Upload(String kind, String fileName, String mediaType, byte[] content) {}

    record JournalEntry(
            long id,
            LocalDate performedOn,
            String description,
            BigDecimal volume,
            String materials) {}

    record Evidence(long id, String kind, String fileName, String mediaType) {}

    record Journal(List<JournalEntry> entries, List<Evidence> evidence) {}

    long append(String login, long project, String code, Entry command);

    long upload(String login, long project, String code, Upload command);

    Journal view(String login, long project, String code);

    byte[] download(String login, long project, String code, long evidenceId, Integer version);
}
