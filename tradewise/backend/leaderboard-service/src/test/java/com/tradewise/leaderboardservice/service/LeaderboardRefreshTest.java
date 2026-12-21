package com.tradewise.leaderboardservice.service;

import com.tradewise.leaderboardservice.dto.LeaderboardEntryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Drives a real refresh against stubbed portfolio and market-data services. */
class LeaderboardRefreshTest {

    private static final int PORTFOLIOS = 30; // more distinct symbols than one price batch allows

    private final List<UUID> ids = IntStream.range(0, PORTFOLIOS).mapToObj(i -> UUID.randomUUID()).toList();
    private final List<Integer> priceBatchSizes = new CopyOnWriteArrayList<>();
    private final AtomicBoolean portfolioServiceDown = new AtomicBoolean(false);

    private LeaderboardService newService() {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(this::respond);
        LeaderboardService service = new LeaderboardService(builder);
        ReflectionTestUtils.setField(service, "portfolioServiceUrl", "http://portfolio.test");
        ReflectionTestUtils.setField(service, "marketDataServiceUrl", "http://market.test");
        return service;
    }

    private Mono<ClientResponse> respond(ClientRequest request) {
        String path = request.url().getPath();
        if (path.equals("/api/portfolios/internal/ids")) {
            return json(ids.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(",", "[", "]")));
        }
        if (path.startsWith("/api/portfolios/")) {
            if (portfolioServiceDown.get()) {
                return Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build());
            }
            int index = ids.indexOf(UUID.fromString(path.split("/")[3]));
            if (path.endsWith("/analytics/internal")) {
                return json("{\"id\":\"" + ids.get(index) + "\",\"name\":\"P" + index + "\",\"userEmail\":\"u" + index + "@x.com\"}");
            }
            return json("[{\"symbol\":\"S" + index + "\",\"quantity\":1,\"purchasePrice\":100}]");
        }
        if (path.equals("/api/market-data/prices/internal")) {
            String[] symbols = request.url().getQuery().replace("symbols=", "").split(",");
            priceBatchSizes.add(symbols.length);
            if (symbols.length > 25) {
                return Mono.just(ClientResponse.create(HttpStatus.BAD_REQUEST).build());
            }
            // Price = 100 + index, so portfolio Pn returns n%.
            List<String> entries = new ArrayList<>();
            for (String symbol : symbols) {
                entries.add("\"" + symbol + "\":" + (100 + Integer.parseInt(symbol.substring(1))));
            }
            return json(entries.stream().collect(Collectors.joining(",", "{", "}")));
        }
        return Mono.just(ClientResponse.create(HttpStatus.NOT_FOUND).build());
    }

    private static Mono<ClientResponse> json(String body) {
        return Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(body)
                .build());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(50);
        }
        assertThat(condition.getAsBoolean()).as("condition reached within 5s").isTrue();
    }

    private static boolean idle(LeaderboardService service) {
        return !((AtomicBoolean) ReflectionTestUtils.getField(service, "updating")).get();
    }

    @Test
    void pricesEverySymbolBySplittingLargeBatches() throws InterruptedException {
        LeaderboardService service = newService();
        service.updateLeaderboard();
        await(() -> !service.getLeaderboard(null).isEmpty());

        assertThat(priceBatchSizes).allMatch(size -> size <= 25);
        assertThat(priceBatchSizes.stream().mapToInt(Integer::intValue).sum()).isEqualTo(PORTFOLIOS);
        // The best portfolios hold the last symbols; they would be ranked on cost (0%) if their prices were dropped.
        LeaderboardEntryResponse top = service.getLeaderboard(null).get(0);
        assertThat(top.getPortfolioName()).isEqualTo("P29");
        assertThat(top.getTotalReturnPercent()).isEqualByComparingTo("29");
    }

    @Test
    void keepsThePreviousRankingWhenNoPortfolioCanBeLoaded() throws InterruptedException {
        LeaderboardService service = newService();
        service.updateLeaderboard();
        await(() -> !service.getLeaderboard(null).isEmpty());
        await(() -> idle(service));
        List<LeaderboardEntryResponse> before = service.getLeaderboard(null);

        portfolioServiceDown.set(true);
        service.updateLeaderboard();
        await(() -> idle(service));

        assertThat(service.getLeaderboard(null)).hasSameSizeAs(before);
        assertThat(service.getLeaderboard(null).get(0).getPortfolioName()).isEqualTo("P29");
    }
}
