package com.tradewise.portfolioservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AddAssetRequest {

    @NotBlank(message = "Symbol is required")
    @Size(max = 20, message = "Symbol must be at most 20 characters")
    @Pattern(regexp = "^\\s*[A-Za-z0-9.:_\\-]+\\s*$", message = "Symbol contains invalid characters")
    private String symbol; // e.g., "AAPL", "BTC-USD"

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be positive")
    private BigDecimal quantity;

    @NotNull(message = "Purchase price is required")
    @Positive(message = "Purchase price must be positive")
    private BigDecimal purchasePrice;

    @NotNull(message = "Purchase date is required")
    private LocalDateTime purchaseDate;
}