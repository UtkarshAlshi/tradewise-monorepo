package com.tradewise.notificationservice.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Aggregates the live trade stream into fixed-length bars per symbol (close price only),
 * keeping a bounded rolling window. Strategy monitors evaluate their indicators on these closes.
 */
@Component
public class PriceSeriesStore {

    private static final class Series {
        private final Deque<Double> closedBars = new ArrayDeque<>();
        private long currentBucket = Long.MIN_VALUE;
        private double currentClose = Double.NaN;
    }

    private final Map<String, Series> seriesBySymbol = new ConcurrentHashMap<>();
    private final long barMillis;
    private final int maxBars;
    private final Clock clock;

    @Autowired
    public PriceSeriesStore(@Value("${notification.monitor.bar-seconds:60}") long barSeconds,
                            @Value("${notification.monitor.max-bars:500}") int maxBars) {
        this(barSeconds, maxBars, Clock.systemUTC());
    }

    PriceSeriesStore(long barSeconds, int maxBars, Clock clock) {
        if (barSeconds <= 0 || maxBars < 2) {
            throw new IllegalArgumentException("bar-seconds must be > 0 and max-bars >= 2");
        }
        this.barMillis = barSeconds * 1000;
        this.maxBars = maxBars;
        this.clock = clock;
    }

    /** Records a trade price and returns the closes (oldest first) including the in-progress bar. */
    public List<Double> record(String symbol, double price) {
        return record(symbol, price, clock.instant());
    }

    List<Double> record(String symbol, double price, Instant at) {
        Series series = seriesBySymbol.computeIfAbsent(symbol.toUpperCase(Locale.ROOT), s -> new Series());
        long bucket = at.toEpochMilli() / barMillis;
        synchronized (series) {
            if (series.currentBucket == Long.MIN_VALUE) {
                series.currentBucket = bucket;
            } else if (bucket > series.currentBucket) {
                series.closedBars.addLast(series.currentClose);
                while (series.closedBars.size() > maxBars - 1) {
                    series.closedBars.removeFirst();
                }
                series.currentBucket = bucket;
            }
            series.currentClose = price;
            return snapshot(series);
        }
    }

    public List<Double> closes(String symbol) {
        Series series = seriesBySymbol.get(symbol.toUpperCase(Locale.ROOT));
        if (series == null) {
            return List.of();
        }
        synchronized (series) {
            return snapshot(series);
        }
    }

    public int barCount(String symbol) {
        return closes(symbol).size();
    }

    private static List<Double> snapshot(Series series) {
        List<Double> closes = new ArrayList<>(series.closedBars.size() + 1);
        closes.addAll(series.closedBars);
        if (!Double.isNaN(series.currentClose)) {
            closes.add(series.currentClose);
        }
        return closes;
    }
}
