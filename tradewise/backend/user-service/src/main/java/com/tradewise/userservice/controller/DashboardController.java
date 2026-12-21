package com.tradewise.userservice.controller;

import com.tradewise.userservice.dto.response.DashboardAnalyticsResponse;
import com.tradewise.userservice.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/analytics")
    public ResponseEntity<DashboardAnalyticsResponse> getDashboardAnalytics(Authentication authentication) {
        return ResponseEntity.ok(dashboardService.buildFor(authentication.getName()));
    }
}
