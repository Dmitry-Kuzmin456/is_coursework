package ru.remkomstroy.service.support;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

import ru.remkomstroy.service.interfaces.MonitoringService;

@Singleton
public class DelayMonitor {
    @Inject MonitoringService service;

    @Schedule(hour = "*", minute = "*/5", persistent = false)
    public void recordOverdueWorks() {
        service.scanDelays();
    }
}
