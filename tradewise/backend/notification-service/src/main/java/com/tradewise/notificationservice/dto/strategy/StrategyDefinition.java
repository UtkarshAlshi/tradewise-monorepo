package com.tradewise.notificationservice.dto.strategy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Mirror of strategy-service's internal strategy response. */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class StrategyDefinition {
    private UUID id;
    private String name;
    private String userEmail;
    private List<Rule> rules = new ArrayList<>();

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Rule {
        private String action;
        private List<Condition> conditions = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Condition {
        private String indicatorA;
        private Map<String, String> indicatorAParams = new HashMap<>();
        private String operator;
        private String indicatorBType;
        private String indicatorBValue;
        private Map<String, String> indicatorBParams = new HashMap<>();
    }
}
