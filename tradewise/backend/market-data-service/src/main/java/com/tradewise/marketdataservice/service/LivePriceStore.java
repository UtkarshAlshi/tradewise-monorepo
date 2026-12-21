package com.tradewise.marketdataservice.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Latest trade prices received from the Finnhub stream. Lets price lookups be answered
 * without spending AlphaVantage quota (25 requests/day on the free plan).
 */
@Component
public class LivePriceStore {

    private record Entry(BigDecimal price, Instant at) {}

    private final Map<String, Entry> prices = new ConcurrentHashMap<>();

    public void update(String symbol, BigDecimal price) {
        if (symbol == null || price == null) {
            return;
        }
        prices.put(symbol.toUpperCase(Locale.ROOT), new Entry(price, Instant.now()));
    }

    public Optional<BigDecimal> get(String symbol, Duration maxAge) {
        Entry entry = prices.get(symbol.toUpperCase(Locale.ROOT));
        if (entry == null || entry.at().isBefore(Instant.now().minus(maxAge))) {
            return Optional.empty();
        }
        return Optional.of(entry.price());
    }
}
