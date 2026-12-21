package com.tradewise.notificationservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A user's request to watch one of their strategies on one symbol and be notified
 * when its BUY or SELL rules become true on the live price stream.
 * The strategy definition is snapshotted at creation so evaluation needs no remote calls.
 */
@Entity
@Table(name = "strategy_monitors",
        uniqueConstraints = @UniqueConstraint(name = "uk_monitor_user_strategy_symbol",
                columnNames = {"user_email", "strategy_id", "symbol"}))
@Getter
@Setter
@NoArgsConstructor
public class StrategyMonitor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_email", nullable = false)
    private String userEmail;

    @Column(name = "strategy_id", nullable = false)
    private UUID strategyId;

    @Column(name = "strategy_name", nullable = false)
    private String strategyName;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(nullable = false)
    private boolean active = true;

    /** JSON snapshot of the strategy rules (see StrategyDefinition). */
    @Column(name = "definition_json", nullable = false, columnDefinition = "TEXT")
    private String definitionJson;

    @Column(name = "last_signal", length = 10)
    private String lastSignal;

    @Column(name = "last_triggered_at")
    private LocalDateTime lastTriggeredAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
