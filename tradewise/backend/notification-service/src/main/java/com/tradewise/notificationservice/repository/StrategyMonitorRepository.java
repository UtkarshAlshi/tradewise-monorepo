package com.tradewise.notificationservice.repository;

import com.tradewise.notificationservice.model.StrategyMonitor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StrategyMonitorRepository extends JpaRepository<StrategyMonitor, Long> {

    List<StrategyMonitor> findByUserEmailOrderByCreatedAtDesc(String userEmail);

    List<StrategyMonitor> findBySymbolAndActiveTrue(String symbol);

    List<StrategyMonitor> findByActiveTrue();

    Optional<StrategyMonitor> findByIdAndUserEmail(Long id, String userEmail);

    boolean existsByUserEmailAndStrategyIdAndSymbol(String userEmail, UUID strategyId, String symbol);

    long countByUserEmailAndActive(String userEmail, boolean active);
}
