package com.tradewise.notificationservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateMonitorRequest {

    @NotNull(message = "active is required")
    private Boolean active;
}
