package com.tradewise.notificationservice.dto;

public record NotificationSummaryResponse(long unreadNotifications, long activeMonitors, long pausedMonitors) {
}
