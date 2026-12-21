package com.tradewise.notificationservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_notifications", indexes = {
        @Index(name = "idx_user_notifications_user", columnList = "user_email, created_at")
})
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_email", nullable = false)
    private String userEmail;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(length = 20)
    private String symbol;

    @Column(name = "strategy_id")
    private UUID strategyId;

    @Column(name = "monitor_id")
    private Long monitorId;

    /** BUY / SELL for strategy signals. */
    @Column(length = 10)
    private String signal;

    @Column(precision = 19, scale = 6)
    private java.math.BigDecimal price;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
