package com.tradewise.leaderboardservice.service;

import com.tradewise.leaderboardservice.dto.LeaderboardEntryResponse;
import com.tradewise.leaderboardservice.dto.PortfolioAssetResponse;
import com.tradewise.leaderboardservice.dto.PortfolioResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

@Service
@Slf4j
public class LeaderboardService {

    private static final int LEADERBOARD_SIZE = 10;
    private static final Duration CALL_TIMEOUT = Duration.ofSeconds(15);

    /** Ranked entries with the real owner email (never returned as-is). */
    private record RankedEntry(LeaderboardEntryResponse entry, String ownerEmail) {}

    private record PortfolioSnapshot(PortfolioResponse portfolio, List<PortfolioAssetResponse> assets) {}

    /** Outcome of loading one portfolio: a snapshot, an empty portfolio (skipped), or a failure. */
    private record SnapshotResult(PortfolioSnapshot snapshot, boolean failed) {
        static final SnapshotResult EMPTY = new SnapshotResult(null, false);
        static final SnapshotResult FAILED = new SnapshotResult(null, true);
    }

    /** market-data-service accepts at most this many symbols per batch request. */
    static final int PRICE_BATCH_SIZE = 25;

    private final WebClient webClient;
    private final AtomicBoolean updating = new AtomicBoolean(false);
    private volatile List<RankedEntry> cachedLeaderboard = List.of();

    @Value("${portfolio.service.url}")
    private String portfolioServiceUrl;

    @Value("${market-data.service.url}")
    private String marketDataServiceUrl;

    public LeaderboardService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    public List<LeaderboardEntryResponse> getLeaderboard(String viewerEmail) {
        return cachedLeaderboard.stream()
                .map(ranked -> {
                    LeaderboardEntryResponse source = ranked.entry();
                    return new LeaderboardEntryResponse(
                            source.getRank(),
                            source.getPortfolioName(),
                            source.getUserEmail(),
                            source.getTotalReturnPercent(),
                            source.getTotalInvested(),
                            source.getMarketValue(),
                            source.getAssetCount(),
                            viewerEmail != null && viewerEmail.equalsIgnoreCase(ranked.ownerEmail()));
                })
                .toList();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initializeLeaderboard() {
        updateLeaderboard();
    }

    @Scheduled(fixedRateString = "${leaderboard.refresh-ms:60000}", initialDelayString = "${leaderboard.refresh-ms:60000}")
    public void updateLeaderboard() {
        if (!updating.compareAndSet(false, true)) {
            log.debug("Leaderboard update already running, skipping");
            return;
        }
        log.info("Starting leaderboard update...");

        fetchPortfolioIds()
                .flatMap(this::fetchPortfolioSnapshot, 8)
                .collectList()
                .flatMap(results -> {
                    long failed = results.stream().filter(SnapshotResult::failed).count();
                    if (!results.isEmpty() && failed == results.size()) {
                        // Portfolio service is down: an all-failed refresh is not an empty platform.
                        return Mono.error(new IllegalStateException(
                                "could not load any of " + results.size() + " portfolios"));
                    }
                    if (failed > 0) {
                        log.warn("Ranking without {} of {} portfolios that failed to load", failed, results.size());
                    }
                    return buildLeaderboard(results.stream()
                            .map(SnapshotResult::snapshot)
                            .filter(java.util.Objects::nonNull)
                            .toList());
                })
                .doFinally(signal -> updating.set(false))
                .subscribe(
                        ranked -> log.info("Leaderboard update successful. Cached {} entries.", ranked.size()),
                        error -> log.warn("Leaderboard update failed (keeping previous ranking): {}", error.getMessage())
                );
    }

    private Flux<UUID> fetchPortfolioIds() {
        return webClient.get()
                .uri(portfolioServiceUrl + "/api/portfolios/internal/ids")
                .retrieve()
                .bodyToFlux(UUID.class)
                .timeout(CALL_TIMEOUT);
    }

    private Mono<SnapshotResult> fetchPortfolioSnapshot(UUID portfolioId) {
        return Mono.zip(fetchPortfolioDetails(portfolioId), fetchAssetsForPortfolio(portfolioId).collectList())
                .map(tuple -> tuple.getT2().isEmpty()
                        ? SnapshotResult.EMPTY
                        : new SnapshotResult(new PortfolioSnapshot(tuple.getT1(), tuple.getT2()), false))
                .defaultIfEmpty(SnapshotResult.FAILED)
                .onErrorResume(error -> {
                    log.warn("Failed to build portfolio snapshot for {}: {}", portfolioId, error.getMessage());
                    return Mono.just(SnapshotResult.FAILED);
                });
    }

    private Mono<PortfolioResponse> fetchPortfolioDetails(UUID portfolioId) {
        return webClient.get()
                .uri(portfolioServiceUrl + "/api/portfolios/" + portfolioId + "/analytics/internal")
                .retrieve()
                .bodyToMono(PortfolioResponse.class)
                .timeout(CALL_TIMEOUT);
    }

    private Flux<PortfolioAssetResponse> fetchAssetsForPortfolio(UUID portfolioId) {
        return webClient.get()
                .uri(portfolioServiceUrl + "/api/portfolios/" + portfolioId + "/assets/internal")
                .retrieve()
                .bodyToFlux(PortfolioAssetResponse.class)
                .timeout(CALL_TIMEOUT);
    }

    private Mono<List<RankedEntry>> buildLeaderboard(List<PortfolioSnapshot> snapshots) {
        if (snapshots.isEmpty()) {
            cachedLeaderboard = List.of();
            return Mono.just(List.of());
        }

        Set<String> symbols = snapshots.stream()
                .flatMap(snapshot -> snapshot.assets().stream())
                .map(asset -> asset.getSymbol().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());

        return fetchCurrentPrices(symbols).map(prices -> {
            List<RankedEntry> sorted = snapshots.stream()
                    .map(snapshot -> score(snapshot, prices))
                    .sorted(Comparator.comparing((RankedEntry r) -> r.entry().getTotalReturnPercent()).reversed()
                            .thenComparing(r -> r.entry().getPortfolioName()))
                    .limit(LEADERBOARD_SIZE)
                    .toList();

            List<RankedEntry> ranked = new ArrayList<>(sorted.size());
            for (int i = 0; i < sorted.size(); i++) {
                sorted.get(i).entry().setRank(i + 1);
                ranked.add(sorted.get(i));
            }
            cachedLeaderboard = List.copyOf(ranked);
            return ranked;
        });
    }

    /**
     * Batch price lookup (served from market-data-service's cache), split into requests of at most
     * {@value #PRICE_BATCH_SIZE} symbols. Missing symbols fall back to cost.
     */
    private Mono<Map<String, BigDecimal>> fetchCurrentPrices(Set<String> symbols) {
        if (symbols.isEmpty()) {
            return Mono.just(Map.of());
        }
        List<String> all = new ArrayList<>(symbols);
        List<List<String>> batches = new ArrayList<>();
        for (int from = 0; from < all.size(); from += PRICE_BATCH_SIZE) {
            batches.add(all.subList(from, Math.min(from + PRICE_BATCH_SIZE, all.size())));
        }
        return Flux.fromIterable(batches)
                .concatMap(this::fetchPriceBatch)
                .collect(java.util.HashMap<String, BigDecimal>::new, Map::putAll)
                .map(prices -> (Map<String, BigDecimal>) prices);
    }

    private Mono<Map<String, BigDecimal>> fetchPriceBatch(List<String> batch) {
        String url = UriComponentsBuilder.fromHttpUrl(marketDataServiceUrl)
                .path("/api/market-data/prices/internal")
                .queryParam("symbols", String.join(",", batch))
                .toUriString();
        return webClient.get()
                .uri(url)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, BigDecimal>>() {})
                .timeout(Duration.ofSeconds(60))
                .onErrorResume(error -> {
                    log.warn("Failed to fetch prices for {} symbols, ranking them on cost basis: {}",
                            batch.size(), error.getMessage());
                    return Mono.just(Map.of());
                });
    }

    static RankedEntry score(PortfolioSnapshot snapshot, Map<String, BigDecimal> currentPrices) {
        BigDecimal invested = BigDecimal.ZERO;
        BigDecimal marketValue = BigDecimal.ZERO;

        for (PortfolioAssetResponse asset : snapshot.assets()) {
            BigDecimal quantity = asset.getQuantity();
            BigDecimal cost = asset.getPurchasePrice().multiply(quantity);
            invested = invested.add(cost);
            BigDecimal price = currentPrices.get(asset.getSymbol().toUpperCase(Locale.ROOT));
            marketValue = marketValue.add(price == null ? cost : price.multiply(quantity));
        }

        BigDecimal returnPercent = invested.signum() == 0 ? BigDecimal.ZERO
                : marketValue.subtract(invested).divide(invested, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));

        String owner = snapshot.portfolio().getUserEmail();
        LeaderboardEntryResponse entry = new LeaderboardEntryResponse(
                0,
                snapshot.portfolio().getName(),
                maskEmail(owner),
                returnPercent.setScale(2, RoundingMode.HALF_UP),
                invested.setScale(2, RoundingMode.HALF_UP),
                marketValue.setScale(2, RoundingMode.HALF_UP),
                snapshot.assets().size(),
                false);
        return new RankedEntry(entry, owner);
    }

    static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "anonymous";
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return email.charAt(0) + "***";
        }
        String local = email.substring(0, at);
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***" + email.substring(at);
    }
}
