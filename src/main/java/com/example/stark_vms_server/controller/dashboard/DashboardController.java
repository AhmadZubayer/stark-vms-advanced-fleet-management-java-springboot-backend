package com.example.stark_vms_server.controller.dashboard;

import com.example.stark_vms_server.dto.SendResponse;
import com.example.stark_vms_server.dto.dashboard.DashboardSummary;
import com.example.stark_vms_server.service.dashboard.DashboardService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/api/dashboard")
    public ResponseEntity<SendResponse<DashboardSummary>> get(@AuthenticationPrincipal Jwt user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(SendResponse.ok("Dashboard loaded successfully.", dashboard.summarize(user.getSubject())));
    }
}
