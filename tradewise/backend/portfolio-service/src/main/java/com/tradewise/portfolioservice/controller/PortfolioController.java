package com.tradewise.portfolioservice.controller;

import com.tradewise.portfolioservice.dto.AddAssetRequest;
import com.tradewise.portfolioservice.dto.CreatePortfolioRequest;
import com.tradewise.portfolioservice.dto.UpdatePortfolioRequest;
import com.tradewise.portfolioservice.dto.response.PortfolioAssetResponse;
import com.tradewise.portfolioservice.dto.response.PortfolioResponse;
import com.tradewise.portfolioservice.service.PortfolioService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * User-facing endpoints rely on the {@code X-User-Email} header injected by the API gateway
 * after JWT validation. Endpoints under {@code /internal} are for other services only and are
 * rejected by the gateway.
 */
@RestController
@RequestMapping("/api/portfolios")
public class PortfolioController {

    private static final Logger log = LoggerFactory.getLogger(PortfolioController.class);
    private static final String USER_HEADER = "X-User-Email";

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @PostMapping
    public ResponseEntity<PortfolioResponse> createPortfolio(
            @Valid @RequestBody CreatePortfolioRequest request,
            @RequestHeader(USER_HEADER) String userEmail) {

        log.info("Creating portfolio for user {}", userEmail);
        return new ResponseEntity<>(portfolioService.createPortfolio(request, userEmail), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<PortfolioResponse>> getPortfolios(@RequestHeader(USER_HEADER) String userEmail) {
        return ResponseEntity.ok(portfolioService.getPortfoliosByUser(userEmail));
    }

    /** All holdings across every portfolio of the current user. */
    @GetMapping("/assets")
    public ResponseEntity<List<PortfolioAssetResponse>> getAllAssets(@RequestHeader(USER_HEADER) String userEmail) {
        return ResponseEntity.ok(portfolioService.getAllAssetsForUser(userEmail));
    }

    @GetMapping("/{portfolioId}")
    public ResponseEntity<PortfolioResponse> getPortfolio(
            @PathVariable UUID portfolioId,
            @RequestHeader(USER_HEADER) String userEmail) {
        return ResponseEntity.ok(portfolioService.getPortfolio(portfolioId, userEmail));
    }

    @PutMapping("/{portfolioId}")
    public ResponseEntity<PortfolioResponse> updatePortfolio(
            @PathVariable UUID portfolioId,
            @Valid @RequestBody UpdatePortfolioRequest request,
            @RequestHeader(USER_HEADER) String userEmail) {
        return ResponseEntity.ok(portfolioService.updatePortfolio(portfolioId, request, userEmail));
    }

    @DeleteMapping("/{portfolioId}")
    public ResponseEntity<Void> deletePortfolio(
            @PathVariable UUID portfolioId,
            @RequestHeader(USER_HEADER) String userEmail) {
        portfolioService.deletePortfolio(portfolioId, userEmail);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{portfolioId}/assets")
    public ResponseEntity<PortfolioAssetResponse> addAssetToPortfolio(
            @PathVariable UUID portfolioId,
            @Valid @RequestBody AddAssetRequest request,
            @RequestHeader(USER_HEADER) String userEmail) {
        return new ResponseEntity<>(portfolioService.addAssetToPortfolio(portfolioId, request, userEmail),
                HttpStatus.CREATED);
    }

    @GetMapping("/{portfolioId}/assets")
    public ResponseEntity<List<PortfolioAssetResponse>> getAssetsForPortfolio(
            @PathVariable UUID portfolioId,
            @RequestHeader(USER_HEADER) String userEmail) {
        return ResponseEntity.ok(portfolioService.getAssetsForPortfolio(portfolioId, userEmail));
    }

    @DeleteMapping("/{portfolioId}/assets/{assetId}")
    public ResponseEntity<Void> deleteAsset(
            @PathVariable UUID portfolioId,
            @PathVariable UUID assetId,
            @RequestHeader(USER_HEADER) String userEmail) {
        portfolioService.deleteAssetFromPortfolio(portfolioId, assetId, userEmail);
        return ResponseEntity.noContent().build();
    }

    // ---- Internal endpoints (blocked by the API gateway) ----

    @GetMapping("/internal/ids")
    public ResponseEntity<List<UUID>> getAllPortfolioIds() {
        return ResponseEntity.ok(portfolioService.getAllPortfolioIds());
    }

    @GetMapping("/{id}/analytics/internal")
    public ResponseEntity<PortfolioResponse> getPortfolioForAnalytics(@PathVariable UUID id) {
        return ResponseEntity.ok(portfolioService.getPortfolioForAnalytics(id));
    }

    @GetMapping("/{id}/assets/internal")
    public ResponseEntity<List<PortfolioAssetResponse>> getAssetsForPortfolioInternal(@PathVariable UUID id) {
        return ResponseEntity.ok(portfolioService.getAssetsForPortfolioInternal(id));
    }
}
