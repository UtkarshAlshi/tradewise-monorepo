package com.tradewise.notificationservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradewise.notificationservice.dto.CreateMonitorRequest;
import com.tradewise.notificationservice.dto.MonitorResponse;
import com.tradewise.notificationservice.dto.strategy.StrategyDefinition;
import com.tradewise.notificationservice.exception.ApiException;
import com.tradewise.notificationservice.exception.ResourceNotFoundException;
import com.tradewise.notificationservice.model.Notification;
import com.tradewise.notificationservice.model.StrategyMonitor;
import com.tradewise.notificationservice.repository.StrategyMonitorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Manages strategy monitors and evaluates them on every live price tick.
 * A notification is sent when a BUY or SELL rule switches from false to true (edge triggered),
 * subject to a per-monitor cooldown, so a condition that stays true does not spam the user.
 */
@Service
public class MonitorService {

    private static final Logger log = LoggerFactory.getLogger(MonitorService.class);
    private static final int MAX_MONITORS_PER_USER = 50;

    private record MonitorState(boolean buy, boolean sell) {}

    private final StrategyMonitorRepository monitorRepository;
    private final StrategyClient strategyClient;
    private final NotificationService notificationService;
    private final PriceSeriesStore priceSeriesStore;
    private final ObjectMapper objectMapper;
    private final Duration cooldown;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    /** Symbols with at least one active monitor, so ticks for other symbols skip the database entirely. */
    private volatile Set<String> monitoredSymbols = Set.of();

    /** Last evaluated signal state per monitor id (edge detection). */
    private final Map<Long, MonitorState> states = new ConcurrentHashMap<>();
    /** Parsed definitions, so JSON is not re-parsed on every tick. */
    private final Map<Long, StrategyDefinition> definitions = new ConcurrentHashMap<>();

    public MonitorService(StrategyMonitorRepository monitorRepository,
                          StrategyClient strategyClient,
                          NotificationService notificationService,
                          PriceSeriesStore priceSeriesStore,
                          ObjectMapper objectMapper,
                          PlatformTransactionManager transactionManager,
                          @Value("${notification.monitor.cooldown:PT5M}") Duration cooldown) {
        this.monitorRepository = monitorRepository;
        this.strategyClient = strategyClient;
        this.notificationService = notificationService;
        this.priceSeriesStore = priceSeriesStore;
        this.objectMapper = objectMapper;
        this.cooldown = cooldown;
        this.clock = Clock.systemDefaultZone();
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Scheduled(fixedDelayString = "${notification.monitor.symbol-refresh-ms:30000}", initialDelay = 0)
    public void refreshMonitoredSymbols() {
        try {
            monitoredSymbols = monitorRepository.findByActiveTrue().stream()
                    .map(StrategyMonitor::getSymbol)
                    .collect(Collectors.toUnmodifiableSet());
        } catch (Exception e) {
            log.warn("Could not refresh monitored symbols: {}", e.getMessage());
        }
    }

    // ---------------------------------------------------------------- CRUD

    @Transactional
    public MonitorResponse create(CreateMonitorRequest request, String userEmail) {
        String symbol = request.getSymbol().trim().toUpperCase(Locale.ROOT);

        if (monitorRepository.existsByUserEmailAndStrategyIdAndSymbol(userEmail, request.getStrategyId(), symbol)) {
            throw new ApiException(HttpStatus.CONFLICT, "This strategy is already monitored for " + symbol);
        }
        if (monitorRepository.findByUserEmailOrderByCreatedAtDesc(userEmail).size() >= MAX_MONITORS_PER_USER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Monitor limit reached (" + MAX_MONITORS_PER_USER + ")");
        }

        StrategyDefinition definition = strategyClient.fetch(request.getStrategyId(), userEmail);
        if (definition.getUserEmail() == null || !definition.getUserEmail().equalsIgnoreCase(userEmail)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not own this strategy");
        }
        boolean hasBuyRule = definition.getRules().stream()
                .anyMatch(r -> "BUY".equalsIgnoreCase(r.getAction()) && !r.getConditions().isEmpty());
        if (!hasBuyRule) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Strategy has no BUY rule to monitor");
        }

        StrategyMonitor monitor = new StrategyMonitor();
        monitor.setUserEmail(userEmail);
        monitor.setStrategyId(definition.getId());
        monitor.setStrategyName(definition.getName());
        monitor.setSymbol(symbol);
        monitor.setActive(true);
        monitor.setDefinitionJson(toJson(definition));
        StrategyMonitor saved = monitorRepository.save(monitor);
        definitions.put(saved.getId(), definition);
        refreshAfterCommit();

        log.info("User {} now monitors strategy '{}' on {}", userEmail, definition.getName(), symbol);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<MonitorResponse> list(String userEmail) {
        return monitorRepository.findByUserEmailOrderByCreatedAtDesc(userEmail).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public MonitorResponse setActive(Long id, boolean active, String userEmail) {
        StrategyMonitor monitor = owned(id, userEmail);
        monitor.setActive(active);
        states.remove(id);
        refreshAfterCommit();
        return toResponse(monitor);
    }

    @Transactional
    public void delete(Long id, String userEmail) {
        monitorRepository.delete(owned(id, userEmail));
        states.remove(id);
        definitions.remove(id);
        refreshAfterCommit();
    }

    private void refreshAfterCommit() {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            refreshMonitoredSymbols();
                        }
                    });
        } else {
            refreshMonitoredSymbols();
        }
    }

    // ---------------------------------------------------------- Evaluation

    /** Called for every live price update. Always records the price so history builds up. */
    public void onPrice(String symbol, BigDecimal price) {
        List<Double> closes = priceSeriesStore.record(symbol, price.doubleValue());
        if (!monitoredSymbols.contains(symbol)) {
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            for (StrategyMonitor monitor : monitorRepository.findBySymbolAndActiveTrue(symbol)) {
                try {
                    evaluate(monitor, closes, price);
                } catch (Exception e) {
                    log.warn("Failed to evaluate monitor {}: {}", monitor.getId(), e.getMessage());
                }
            }
        });
    }

    private void evaluate(StrategyMonitor monitor, List<Double> closes, BigDecimal price) {
        StrategyDefinition definition = definitionOf(monitor);
        RuleEvaluator.Signals signals = RuleEvaluator.evaluate(definition, closes);
        if (signals == null) {
            return; // still warming up
        }

        MonitorState previous = states.put(monitor.getId(), new MonitorState(signals.buy(), signals.sell()));
        if (previous == null) {
            // First evaluation after (re)start: establish the baseline without alerting,
            // otherwise every already-true condition would fire on startup.
            return;
        }

        String signal = null;
        if (signals.buy() && !previous.buy()) {
            signal = "BUY";
        } else if (signals.sell() && !previous.sell()) {
            signal = "SELL";
        }
        if (signal == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (monitor.getLastTriggeredAt() != null && monitor.getLastTriggeredAt().plus(cooldown).isAfter(now)) {
            return;
        }

        monitor.setLastSignal(signal);
        monitor.setLastTriggeredAt(now);

        Notification notification = new Notification();
        notification.setUserEmail(monitor.getUserEmail());
        notification.setType("STRATEGY_SIGNAL");
        notification.setSignal(signal);
        notification.setSymbol(monitor.getSymbol());
        notification.setStrategyId(monitor.getStrategyId());
        notification.setMonitorId(monitor.getId());
        notification.setPrice(price);
        notification.setMessage(String.format("%s signal: '%s' on %s at %s",
                signal, monitor.getStrategyName(), monitor.getSymbol(), price.stripTrailingZeros().toPlainString()));
        notification.setCreatedAt(now);

        notificationService.createAndPush(notification);
        log.info("Monitor {} fired {} for {} at {}", monitor.getId(), signal, monitor.getSymbol(), price);
    }

    // ------------------------------------------------------------- helpers

    private StrategyMonitor owned(Long id, String userEmail) {
        return monitorRepository.findByIdAndUserEmail(id, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Monitor not found"));
    }

    private StrategyDefinition definitionOf(StrategyMonitor monitor) {
        return definitions.computeIfAbsent(monitor.getId(), id -> {
            try {
                return objectMapper.readValue(monitor.getDefinitionJson(), StrategyDefinition.class);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Corrupt strategy snapshot for monitor " + id, e);
            }
        });
    }

    private MonitorResponse toResponse(StrategyMonitor monitor) {
        int required;
        try {
            required = RuleEvaluator.requiredBars(definitionOf(monitor));
        } catch (Exception e) {
            required = 0;
        }
        return MonitorResponse.of(monitor, priceSeriesStore.barCount(monitor.getSymbol()), required);
    }

    private String toJson(StrategyDefinition definition) {
        try {
            return objectMapper.writeValueAsString(definition);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise strategy", e);
        }
    }
}
