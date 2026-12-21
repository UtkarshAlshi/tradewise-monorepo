package com.tradewise.backtestingservice.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class BacktestRequest {

    @NotNull(message = "Strategy ID is required")
    private UUID strategyId;

    @NotBlank(message = "Symbol is required")
    @Pattern(regexp = "^\\s*[A-Za-z0-9.:_\\-]{1,20}\\s*$", message = "Symbol contains invalid characters")
    private String symbol;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotNull(message = "Initial cash is required")
    @DecimalMin(value = "1", message = "Initial cash must be at least 1")
    @DecimalMax(value = "1000000000", message = "Initial cash must be at most 1,000,000,000")
    private BigDecimal initialCash;

    @AssertTrue(message = "Start date must be before end date")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || startDate.isBefore(endDate);
    }
}
