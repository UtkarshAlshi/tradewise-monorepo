package com.tradewise.notificationservice.controller;

import com.tradewise.notificationservice.dto.CreateMonitorRequest;
import com.tradewise.notificationservice.dto.MonitorResponse;
import com.tradewise.notificationservice.dto.NotificationResponse;
import com.tradewise.notificationservice.dto.NotificationSummaryResponse;
import com.tradewise.notificationservice.dto.UpdateMonitorRequest;
import com.tradewise.notificationservice.service.MonitorService;
import com.tradewise.notificationservice.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private static final String USER_HEADER = "X-User-Email";

    private final NotificationService notificationService;
    private final MonitorService monitorService;

    public NotificationController(NotificationService notificationService, MonitorService monitorService) {
        this.notificationService = notificationService;
        this.monitorService = monitorService;
    }

    // ---- Notifications

    @GetMapping
    public List<NotificationResponse> list(@RequestHeader(USER_HEADER) String userEmail,
                                           @RequestParam(defaultValue = "50") int limit) {
        return notificationService.list(userEmail, limit);
    }

    @GetMapping("/summary")
    public NotificationSummaryResponse summary(@RequestHeader(USER_HEADER) String userEmail) {
        return notificationService.summary(userEmail);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable Long id, @RequestHeader(USER_HEADER) String userEmail) {
        return notificationService.markRead(id, userEmail);
    }

    @PostMapping("/read-all")
    public Map<String, Integer> markAllRead(@RequestHeader(USER_HEADER) String userEmail) {
        return Map.of("updated", notificationService.markAllRead(userEmail));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @RequestHeader(USER_HEADER) String userEmail) {
        notificationService.delete(id, userEmail);
        return ResponseEntity.noContent().build();
    }

    // ---- Strategy monitors (live alerts)

    @GetMapping("/monitors")
    public List<MonitorResponse> monitors(@RequestHeader(USER_HEADER) String userEmail) {
        return monitorService.list(userEmail);
    }

    @PostMapping("/monitors")
    public ResponseEntity<MonitorResponse> createMonitor(@Valid @RequestBody CreateMonitorRequest request,
                                                         @RequestHeader(USER_HEADER) String userEmail) {
        return new ResponseEntity<>(monitorService.create(request, userEmail), HttpStatus.CREATED);
    }

    @PatchMapping("/monitors/{id}")
    public MonitorResponse updateMonitor(@PathVariable Long id,
                                         @Valid @RequestBody UpdateMonitorRequest request,
                                         @RequestHeader(USER_HEADER) String userEmail) {
        return monitorService.setActive(id, request.getActive(), userEmail);
    }

    @DeleteMapping("/monitors/{id}")
    public ResponseEntity<Void> deleteMonitor(@PathVariable Long id, @RequestHeader(USER_HEADER) String userEmail) {
        monitorService.delete(id, userEmail);
        return ResponseEntity.noContent().build();
    }
}
