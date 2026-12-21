package com.tradewise.strategyservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StrategyResponse {
    private UUID id;
    private String name;
    private String description;
    private LocalDateTime createdAt;
    private String userEmail;
    private int buyRules;
    private int sellRules;
    private int totalConditions;
}
