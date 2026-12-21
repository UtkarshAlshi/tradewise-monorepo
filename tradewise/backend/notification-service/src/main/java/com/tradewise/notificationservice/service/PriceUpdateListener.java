package com.tradewise.notificationservice.service;

import com.tradewise.notificationservice.dto.StockPriceUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Consumes the price stream published by market-data-service. */
@Component
public class PriceUpdateListener {

    private static final Logger logger = LoggerFactory.getLogger(PriceUpdateListener.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final MonitorService monitorService;
    private final long broadcastIntervalMs;
    private final Map<String, Long> lastBroadcast = new ConcurrentHashMap<>();

    public PriceUpdateListener(SimpMessagingTemplate messagingTemplate,
                               MonitorService monitorService,
                               @Value("${notification.price-broadcast-interval-ms:500}") long broadcastIntervalMs) {
        this.messagingTemplate = messagingTemplate;
        this.monitorService = monitorService;
        this.broadcastIntervalMs = broadcastIntervalMs;
    }

    /** Pushes prices to browsers, throttled per symbol (Finnhub can send many trades per second). */
    @KafkaListener(topics = "price-updates", groupId = "price-broadcasters")
    public void broadcastPriceUpdate(StockPriceUpdate update) {
        if (!isValid(update)) {
            return;
        }
        String symbol = update.getSymbol().toUpperCase(Locale.ROOT);
        update.setSymbol(symbol);

        long now = System.currentTimeMillis();
        Long previous = lastBroadcast.get(symbol);
        if (previous != null && now - previous < broadcastIntervalMs) {
            return;
        }
        lastBroadcast.put(symbol, now);
        messagingTemplate.convertAndSend("/topic/prices/" + symbol, update);
        logger.debug("Broadcast {} -> {}", symbol, update.getPrice());
    }

    /** Feeds every trade into the bar aggregator and evaluates the user's strategy monitors. */
    @KafkaListener(topics = "price-updates", groupId = "strategy-checkers")
    public void evaluateMonitors(StockPriceUpdate update) {
        if (!isValid(update)) {
            return;
        }
        monitorService.onPrice(update.getSymbol().toUpperCase(Locale.ROOT), update.getPrice());
    }

    private static boolean isValid(StockPriceUpdate update) {
        return update != null && update.getSymbol() != null && update.getPrice() != null
                && update.getPrice().signum() > 0;
    }
}
