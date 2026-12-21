package com.tradewise.notificationservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradewise.notificationservice.dto.strategy.StrategyDefinition;
import com.tradewise.notificationservice.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.UUID;

/** Fetches a strategy definition from strategy-service on behalf of a user (ownership is enforced there). */
@Component
public class StrategyClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String strategyServiceUrl;

    public StrategyClient(RestTemplateBuilder builder,
                          ObjectMapper objectMapper,
                          @Value("${strategy.service.url:http://strategy-service:8083}") String strategyServiceUrl) {
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(10)).build();
        this.objectMapper = objectMapper;
        this.strategyServiceUrl = strategyServiceUrl;
    }

    public StrategyDefinition fetch(UUID strategyId, String userEmail) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Email", userEmail);
        try {
            StrategyDefinition definition = restTemplate.exchange(
                    strategyServiceUrl + "/api/strategies/" + strategyId + "/internal",
                    HttpMethod.GET, new HttpEntity<>(headers), StrategyDefinition.class).getBody();
            if (definition == null) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Strategy not found");
            }
            return definition;
        } catch (HttpStatusCodeException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            String message = messageOf(ex.getResponseBodyAsString());
            if (status != null && status.is4xxClientError()) {
                throw new ApiException(status, message != null ? message : "Strategy request rejected");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Strategy service failed");
        } catch (ResourceAccessException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Strategy service is unavailable");
        }
    }

    private String messageOf(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            return node.hasNonNull("message") ? node.get("message").asText() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
