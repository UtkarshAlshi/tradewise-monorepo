package com.tradewise.userservice.service;

import com.tradewise.userservice.dto.response.DashboardAnalyticsResponse;
import com.tradewise.userservice.dto.response.DashboardAnalyticsResponse.PortfolioGrowthPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Aggregates a per-user overview from the portfolio, strategy, market-data and
 * notification services. Every downstream call is best effort: if one service is
 * unavailable the dashboard still renders with what is known.
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);
    private static final String USER_HEADER = "X-User-Email";

    private final RestTemplate restTemplate;
    private final String portfolioServiceUrl;
    private final String strategyServiceUrl;
    private final String marketDataServiceUrl;
    private final String notificationServiceUrl;

    public DashboardService(RestTemplate restTemplate,
                            @Value("${portfolio.service.url:http://portfolio-service:8082}") String portfolioServiceUrl,
                            @Value("${strategy.service.url:http://strategy-service:8083}") String strategyServiceUrl,
                            @Value("${market-data.service.url:http://market-data-service:8084}") String marketDataServiceUrl,
                            @Value("${notification.service.url:http://notification-service:8086}") String notificationServiceUrl) {
        this.restTemplate = restTemplate;
        this.portfolioServiceUrl = portfolioServiceUrl;
        this.strategyServiceUrl = strategyServiceUrl;
        this.marketDataServiceUrl = marketDataServiceUrl;
        this.notificationServiceUrl = notificationServiceUrl;
    }

    public DashboardAnalyticsResponse buildFor(String userEmail) {
        HttpEntity<Void> entity = new HttpEntity<>(userHeaders(userEmail));

        List<Map<String, Object>> portfolios = getList(portfolioServiceUrl + "/api/portfolios", entity, "portfolios");
        List<Map<String, Object>> assets = getList(portfolioServiceUrl + "/api/portfolios/assets", entity, "assets");
        List<Map<String, Object>> strategies = getList(strategyServiceUrl + "/api/strategies", entity, "strategies");
        Map<String, Object> alertSummary = getMap(notificationServiceUrl + "/api/notifications/summary", entity, "notification summary");

        Set<String> symbols = new LinkedHashSet<>();
        for (Map<String, Object> asset : assets) {
            Object symbol = asset.get("symbol");
            if (symbol != null) {
                symbols.add(symbol.toString().toUpperCase());
            }
        }
        Map<String, BigDecimal> prices = fetchPrices(symbols);

        BigDecimal invested = BigDecimal.ZERO;
        BigDecimal marketValue = BigDecimal.ZERO;
        int pricedAssets = 0;
        TreeMap<YearMonth, BigDecimal> investedByMonth = new TreeMap<>();

        for (Map<String, Object> asset : assets) {
            BigDecimal quantity = toDecimal(asset.get("quantity"));
            BigDecimal purchasePrice = toDecimal(asset.get("purchasePrice"));
            BigDecimal cost = quantity.multiply(purchasePrice);
            invested = invested.add(cost);

            String symbol = String.valueOf(asset.get("symbol")).toUpperCase();
            BigDecimal livePrice = prices.get(symbol);
            if (livePrice != null) {
                pricedAssets++;
                marketValue = marketValue.add(quantity.multiply(livePrice));
            } else {
                marketValue = marketValue.add(cost);
            }

            YearMonth month = parseMonth(asset.get("purchaseDate"));
            if (month != null) {
                investedByMonth.merge(month, cost, BigDecimal::add);
            }
        }

        BigDecimal pnl = marketValue.subtract(invested);
        double changePercent = invested.signum() == 0 ? 0.0
                : pnl.divide(invested, 6, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue();

        int activeMonitors = toInt(alertSummary.get("activeMonitors"));
        int pausedMonitors = toInt(alertSummary.get("pausedMonitors"));

        return DashboardAnalyticsResponse.builder()
                .totalBalance(round(marketValue))
                .totalInvested(round(invested))
                .unrealizedProfitLoss(round(pnl))
                .balanceChangePercent(Math.round(changePercent * 100.0) / 100.0)
                .totalStrategies(strategies.size())
                .activeStrategies(activeMonitors)
                .pausedStrategies(pausedMonitors)
                .totalPortfolios(portfolios.size())
                .totalAssets(assets.size())
                .pricedAssets(pricedAssets)
                .unreadNotifications(toInt(alertSummary.get("unreadNotifications")))
                .portfolioGrowth(cumulativeGrowth(investedByMonth))
                .build();
    }

    private List<PortfolioGrowthPoint> cumulativeGrowth(TreeMap<YearMonth, BigDecimal> investedByMonth) {
        if (investedByMonth.isEmpty()) {
            return Collections.emptyList();
        }
        List<PortfolioGrowthPoint> points = new ArrayList<>();
        BigDecimal running = BigDecimal.ZERO;
        YearMonth cursor = investedByMonth.firstKey();
        YearMonth last = investedByMonth.lastKey();
        // Fill gaps so the chart has one point per month; cap to the last 24 months.
        while (!cursor.isAfter(last)) {
            running = running.add(investedByMonth.getOrDefault(cursor, BigDecimal.ZERO));
            points.add(new PortfolioGrowthPoint(cursor.toString(), round(running)));
            cursor = cursor.plusMonths(1);
        }
        return points.size() > 24 ? points.subList(points.size() - 24, points.size()) : points;
    }

    /** market-data-service accepts at most this many symbols per batch request. */
    static final int PRICE_BATCH_SIZE = 25;

    private Map<String, BigDecimal> fetchPrices(Set<String> symbols) {
        Map<String, BigDecimal> prices = new HashMap<>();
        List<String> all = new ArrayList<>(symbols);
        for (int from = 0; from < all.size(); from += PRICE_BATCH_SIZE) {
            List<String> batch = all.subList(from, Math.min(from + PRICE_BATCH_SIZE, all.size()));
            String url = UriComponentsBuilder.fromHttpUrl(marketDataServiceUrl)
                    .path("/api/market-data/prices/internal")
                    .queryParam("symbols", String.join(",", batch))
                    .toUriString();
            try {
                ResponseEntity<Map<String, BigDecimal>> response = restTemplate.exchange(
                        url, HttpMethod.GET, null, new ParameterizedTypeReference<Map<String, BigDecimal>>() {});
                if (response.getBody() != null) {
                    prices.putAll(response.getBody());
                }
            } catch (Exception e) {
                // Best effort: symbols of a failed batch are valued at cost.
                log.warn("Could not fetch prices for dashboard: {}", e.getMessage());
            }
        }
        return prices;
    }

    private List<Map<String, Object>> getList(String url, HttpEntity<Void> entity, String label) {
        try {
            ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, new ParameterizedTypeReference<List<Map<String, Object>>>() {});
            return response.getBody() == null ? Collections.emptyList() : response.getBody();
        } catch (Exception e) {
            log.warn("Could not fetch {} for dashboard: {}", label, e.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<String, Object> getMap(String url, HttpEntity<Void> entity, String label) {
        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, new ParameterizedTypeReference<Map<String, Object>>() {});
            return response.getBody() == null ? Collections.emptyMap() : response.getBody();
        } catch (Exception e) {
            log.warn("Could not fetch {} for dashboard: {}", label, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private static HttpHeaders userHeaders(String userEmail) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(USER_HEADER, userEmail);
        return headers;
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static int toInt(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static YearMonth parseMonth(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return YearMonth.from(LocalDateTime.parse(value.toString()));
        } catch (Exception e) {
            return null;
        }
    }

    private static double round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
