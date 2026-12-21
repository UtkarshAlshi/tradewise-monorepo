package com.tradewise.apigateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class EdgeProtectionGlobalFilterTest {

    private final EdgeProtectionGlobalFilter filter = new EdgeProtectionGlobalFilter();

    @Test
    void blocksInternalEndpoints() {
        for (String path : new String[]{"/api/portfolios/internal/ids", "/api/portfolios/1/assets/internal",
                "/api/market-data/history/internal", "/api/strategies/x/INTERNAL"}) {
            MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
            AtomicReference<Boolean> forwarded = new AtomicReference<>(false);

            filter.filter(exchange, ex -> {
                forwarded.set(true);
                return Mono.empty();
            }).block();

            assertThat(forwarded.get()).as(path).isFalse();
            assertThat(exchange.getResponse().getStatusCode()).as(path).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Test
    void doesNotBlockPathsThatOnlyContainTheWord() {
        assertThat(EdgeProtectionGlobalFilter.isInternalPath("/api/portfolios/internals")).isFalse();
        assertThat(EdgeProtectionGlobalFilter.isInternalPath("/api/market-data/INTERNATIONAL")).isFalse();
    }

    @Test
    void stripsClientSuppliedUserHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/leaderboard").header("X-User-Email", "victim@example.com"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        assertThat(forwarded.get().getRequest().getHeaders().containsKey("X-User-Email")).isFalse();
    }
}
