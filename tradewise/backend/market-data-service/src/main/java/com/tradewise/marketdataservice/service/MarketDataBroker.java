package com.tradewise.marketdataservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradewise.marketdataservice.dto.finnhub.FinnhubMessage;
import com.tradewise.marketdataservice.dto.finnhub.FinnhubTrade;
import com.tradewise.marketdataservice.dto.response.StockPriceUpdate;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class MarketDataBroker {

    private static final Logger logger = LoggerFactory.getLogger(MarketDataBroker.class);

    private static final List<String> SYMBOLS_TO_SUBSCRIBE = List.of(
            "AAPL", "MSFT", "GOOGL", "AMZN", "IBM", "BINANCE:BTCUSDT", "BINANCE:ETHUSDT"
    );

    @Value("${tradewise.app.finnhub.apikey}")
    private String finnhubApiKey;

    @Value("${tradewise.app.finnhub.websocket.url}")
    private String finnhubWsUrl;

    @Value("${tradewise.app.finnhub.enabled:true}")
    private boolean enabled;

    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, StockPriceUpdate> kafkaTemplate;
    private final LivePriceStore livePriceStore;
    private final ScheduledExecutorService reconnectExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "finnhub-reconnect");
        thread.setDaemon(true);
        return thread;
    });

    private volatile WebSocketClient webSocketClient;
    private volatile boolean shuttingDown = false;
    private volatile int reconnectAttempts = 0;

    public MarketDataBroker(ObjectMapper objectMapper,
                            KafkaTemplate<String, StockPriceUpdate> kafkaTemplate,
                            LivePriceStore livePriceStore) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.livePriceStore = livePriceStore;
    }

    @PostConstruct
    public void connect() {
        if (!enabled) {
            logger.info("Finnhub streaming disabled (tradewise.app.finnhub.enabled=false)");
            return;
        }
        if (finnhubApiKey == null || finnhubApiKey.isBlank()) {
            logger.warn("FINNHUB_API_KEY is not set. Live price streaming is disabled; "
                    + "prices fall back to AlphaVantage quotes.");
            return;
        }
        connectToFinnhub();
    }

    private void connectToFinnhub() {
        if (shuttingDown) {
            return;
        }
        try {
            URI uri = new URI(finnhubWsUrl + "?token=" + finnhubApiKey);

            this.webSocketClient = new WebSocketClient(uri) {
                @Override
                public void onOpen(ServerHandshake handshakedata) {
                    logger.info("Connected to Finnhub WebSocket");
                    reconnectAttempts = 0;
                    for (String symbol : SYMBOLS_TO_SUBSCRIBE) {
                        String subscribeMessage = String.format("{\"type\":\"subscribe\",\"symbol\":\"%s\"}", symbol);
                        logger.info("Subscribing to {}", symbol);
                        send(subscribeMessage);
                    }
                }

                @Override
                public void onMessage(String message) {
                    try {
                        FinnhubMessage finnhubMessage = objectMapper.readValue(message, FinnhubMessage.class);

                        if ("trade".equalsIgnoreCase(finnhubMessage.getType()) && finnhubMessage.getData() != null) {
                            for (FinnhubTrade trade : finnhubMessage.getData()) {
                                if (trade.getSymbol() != null && trade.getPrice() != null) {
                                    broadcastPrice(trade.getSymbol(), trade.getPrice());
                                }
                            }
                        }
                    } catch (JsonProcessingException e) {
                        logger.debug("Ignoring non-trade or unparsable Finnhub message");
                    } catch (Exception e) {
                        logger.error("Unexpected error while processing Finnhub message", e);
                    }
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    logger.warn("Disconnected from Finnhub WebSocket. Code: {}, Reason: {}, Remote: {}", code, reason, remote);
                    scheduleReconnect();
                }

                @Override
                public void onError(Exception ex) {
                    logger.error("Finnhub WebSocket error: {}", ex.getMessage());
                }
            };

            logger.info("Connecting to Finnhub WebSocket...");
            this.webSocketClient.connect();
        } catch (Exception e) {
            logger.error("Failed to initialize Finnhub WebSocket", e);
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (shuttingDown || reconnectExecutor.isShutdown()) {
            return;
        }
        // Exponential backoff capped at 5 minutes, so a bad key or outage does not hammer Finnhub.
        long delaySeconds = Math.min(300, 10L * (1L << Math.min(reconnectAttempts, 5)));
        reconnectAttempts++;
        reconnectExecutor.schedule(() -> {
            logger.info("Attempting Finnhub reconnect (attempt {})...", reconnectAttempts);
            connectToFinnhub();
        }, delaySeconds, TimeUnit.SECONDS);
    }

    private void broadcastPrice(String symbol, BigDecimal price) {
        livePriceStore.update(symbol, price);
        StockPriceUpdate update = new StockPriceUpdate(symbol, price);
        kafkaTemplate.send("price-updates", symbol, update);
        logger.debug("Published price update to Kafka: {} -> {}", symbol, price);
    }

    @PreDestroy
    public void shutdown() {
        shuttingDown = true;
        try {
            if (webSocketClient != null) {
                webSocketClient.close();
            }
        } catch (Exception e) {
            logger.warn("Error while closing WebSocket client", e);
        }

        reconnectExecutor.shutdownNow();
    }
}