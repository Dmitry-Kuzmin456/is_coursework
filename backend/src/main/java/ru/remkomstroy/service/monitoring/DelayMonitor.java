package ru.remkomstroy.service.monitoring;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

@Singleton
public class DelayMonitor {
    @Inject MonitoringService service;

    @Schedule(hour = "*", minute = "*/5", persistent = false)
    public void recordOverdueWorks() {
        service.scanDelays();
    }
}
