package com.example.stark_vms_server.service.maintenance;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MaintenanceScheduler {

    static final String TIME_ZONE = "Asia/Dhaka";

    private final MaintenanceService service;

    public MaintenanceScheduler(MaintenanceService service) {
        this.service = service;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = TIME_ZONE)
    public void run() {
        service.startDueMaintenance();
    }
}