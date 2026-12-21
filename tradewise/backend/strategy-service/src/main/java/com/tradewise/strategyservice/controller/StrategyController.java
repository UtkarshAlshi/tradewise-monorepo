package com.tradewise.strategyservice.controller;

import com.tradewise.strategyservice.dto.internal.InternalStrategyResponse;
import com.tradewise.strategyservice.dto.response.StrategyResponse;
import com.tradewise.strategyservice.dto.strategy.CreateStrategyRequest;
import com.tradewise.strategyservice.model.Strategy;
import com.tradewise.strategyservice.service.StrategyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/strategies")
@RequiredArgsConstructor
public class StrategyController {

    private final StrategyService strategyService;

    @PostMapping
    public ResponseEntity<StrategyResponse> createStrategy(
            @Valid @RequestBody CreateStrategyRequest request,
            @RequestHeader("X-User-Email") String userEmail) {

        Strategy savedStrategy = strategyService.createStrategy(request, userEmail);
        return new ResponseEntity<>(StrategyService.toResponse(savedStrategy), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<StrategyResponse>> getStrategies(
            @RequestHeader("X-User-Email") String userEmail) {
        return ResponseEntity.ok(strategyService.getStrategiesByUser(userEmail));
    }

    /** Full definition (rules + conditions) of one of the current user's strategies. */
    @GetMapping("/{id}")
    public ResponseEntity<InternalStrategyResponse> getStrategy(
            @PathVariable UUID id,
            @RequestHeader("X-User-Email") String userEmail) {
        return ResponseEntity.ok(strategyService.getStrategyById(id, userEmail));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStrategy(
            @PathVariable UUID id,
            @RequestHeader("X-User-Email") String userEmail) {
        strategyService.deleteStrategy(id, userEmail);
        return ResponseEntity.noContent().build();
    }

    /** Used by backtesting/notification services. Blocked by the gateway. */
    @GetMapping("/{id}/internal")
    public ResponseEntity<InternalStrategyResponse> getStrategyForBacktest(
            @PathVariable UUID id,
            @RequestHeader("X-User-Email") String userEmail) {
        return ResponseEntity.ok(strategyService.getStrategyById(id, userEmail));
    }
}