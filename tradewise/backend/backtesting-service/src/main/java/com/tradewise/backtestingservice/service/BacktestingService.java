package com.tradewise.backtestingservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradewise.backtestingservice.dto.BacktestRequest;
import com.tradewise.backtestingservice.dto.BarDTO;
import com.tradewise.backtestingservice.dto.internal.InternalStrategyResponse;
import com.tradewise.backtestingservice.dto.response.BacktestReportResponse;
import com.tradewise.backtestingservice.engine.BacktestEngine;
import com.tradewise.backtestingservice.engine.StrategyRuleFactory;
import com.tradewise.backtestingservice.exception.BacktestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseBarSeries;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@Service
public class BacktestingService {

    private static final Logger logger = LoggerFactory.getLogger(BacktestingService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String strategyServiceUrl;
    private final String marketDataServiceUrl;

    public BacktestingService(RestTemplate restTemplate,
                              ObjectMapper objectMapper,
                              @Value("${strategy.service.url:http://strategy-service:8083}") String strategyServiceUrl,
                              @Value("${market-data.service.url:http://market-data-service:8084}") String marketDataServiceUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.strategyServiceUrl = strategyServiceUrl;
        this.marketDataServiceUrl = marketDataServiceUrl;
    }

    public BacktestReportResponse runBacktest(BacktestRequest request, String userEmail) {
        String symbol = request.getSymbol().trim().toUpperCase(Locale.ROOT);
        logger.info("Starting backtest for {} with strategy {}", symbol, request.getStrategyId());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-User-Email", userEmail);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        InternalStrategyResponse strategy = call("strategy service", () -> restTemplate.exchange(
                strategyServiceUrl + "/api/strategies/" + request.getStrategyId() + "/internal",
                HttpMethod.GET, entity, InternalStrategyResponse.class).getBody());

        if (strategy == null) {
            throw new BacktestException(HttpStatus.NOT_FOUND, "Strategy not found");
        }
        if (strategy.getUserEmail() == null || !strategy.getUserEmail().equalsIgnoreCase(userEmail)) {
            throw new BacktestException(HttpStatus.FORBIDDEN, "You do not own this strategy");
        }

        String historyUrl = UriComponentsBuilder.fromHttpUrl(marketDataServiceUrl)
                .path("/api/market-data/history/internal")
                .queryParam("symbol", symbol)
                .queryParam("startDate", request.getStartDate())
                .queryParam("endDate", request.getEndDate())
                .toUriString();

        List<BarDTO> bars = call("market data service", () -> restTemplate.exchange(
                historyUrl, HttpMethod.GET, entity, new ParameterizedTypeReference<List<BarDTO>>() {}).getBody());

        if (bars == null || bars.isEmpty()) {
            throw new BacktestException(HttpStatus.NOT_FOUND,
                    "No market data for " + symbol + " in the selected date range");
        }

        BarSeries series = toBarSeries(symbol, bars);
        StrategyRuleFactory.CompiledStrategy compiled = StrategyRuleFactory.compile(strategy, series);

        if (compiled.unstableBars() >= series.getBarCount()) {
            throw new BacktestException(HttpStatus.BAD_REQUEST, String.format(
                    "The date range has only %d trading days but the strategy's indicators need %d days of "
                            + "warm-up. Choose a longer date range or shorter indicator periods.",
                    series.getBarCount(), compiled.unstableBars()));
        }

        BacktestReportResponse report = BacktestEngine.run(
                strategy.getName(), symbol, series,
                compiled.entryRule(), compiled.exitRule(), compiled.unstableBars(), request.getInitialCash());

        logger.info("Backtest {} on {} finished: {} trades, return {}%",
                strategy.getName(), symbol, report.getTotalTrades(), report.getTotalReturnPercent());
        return report;
    }

    private static BarSeries toBarSeries(String symbol, List<BarDTO> barDTOs) {
        List<BarDTO> sorted = new ArrayList<>(barDTOs);
        sorted.sort(Comparator.comparing(BarDTO::getEndTime));

        BaseBarSeries series = new BaseBarSeries(symbol);
        for (BarDTO dto : sorted) {
            if (dto.getEndTime() == null || dto.getClose() == null) {
                continue;
            }
            if (series.getBarCount() > 0 && !dto.getEndTime().isAfter(series.getLastBar().getEndTime())) {
                continue; // duplicate timestamp
            }
            series.addBar(
                    Duration.ofDays(1),
                    dto.getEndTime(),
                    valueOr(dto.getOpen(), dto.getClose()),
                    valueOr(dto.getHigh(), dto.getClose()),
                    valueOr(dto.getLow(), dto.getClose()),
                    dto.getClose().doubleValue(),
                    dto.getVolume() == null ? 0 : dto.getVolume().doubleValue()
            );
        }
        if (series.isEmpty()) {
            throw new BacktestException(HttpStatus.NOT_FOUND, "Market data for " + symbol + " was empty");
        }
        return series;
    }

    private static double valueOr(java.math.BigDecimal value, java.math.BigDecimal fallback) {
        return (value == null ? fallback : value).doubleValue();
    }

    /**
     * Executes a downstream call and converts failures into a {@link BacktestException} carrying the
     * downstream status and message, so the user sees e.g. "Strategy not found" instead of a generic error.
     */
    private <T> T call(String serviceName, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (HttpStatusCodeException ex) {
            String message = extractMessage(ex.getResponseBodyAsString());
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            if (status == null || status.is5xxServerError()) {
                logger.error("{} failed with {}: {}", serviceName, ex.getStatusCode(), message);
                HttpStatus out = status == HttpStatus.SERVICE_UNAVAILABLE ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
                throw new BacktestException(out, message != null ? message : "The " + serviceName + " failed");
            }
            throw new BacktestException(status, message != null ? message : "The " + serviceName + " rejected the request");
        } catch (ResourceAccessException ex) {
            logger.error("{} unreachable: {}", serviceName, ex.getMessage());
            throw new BacktestException(HttpStatus.BAD_GATEWAY, "The " + serviceName + " is unavailable");
        }
    }

    private String extractMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node.hasNonNull("message")) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
            // not JSON
        }
        return null;
    }
}
