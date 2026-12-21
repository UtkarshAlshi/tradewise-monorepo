package com.tradewise.notificationservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateMonitorRequest {

    @NotNull(message = "strategyId is required")
    private UUID strategyId;

    @NotBlank(message = "symbol is required")
    @Pattern(regexp = "^\\s*[A-Za-z0-9.:_\\-]{1,20}\\s*$", message = "Symbol contains invalid characters")
    private String symbol;
}
