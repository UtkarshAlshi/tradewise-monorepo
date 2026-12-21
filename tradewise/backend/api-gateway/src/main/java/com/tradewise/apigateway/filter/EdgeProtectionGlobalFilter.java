package com.tradewise.apigateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Runs before every route filter and protects the internal network boundary:
 * <ul>
 *     <li>Strips any client supplied {@code X-User-Email} header. Only the
 *     {@code Authentication} filter is allowed to set it, after validating the JWT.
 *     Without this, a client could impersonate any user on routes that do not
 *     carry the Authentication filter.</li>
 *     <li>Blocks service-to-service endpoints (any path segment named {@code internal})
 *     so they cannot be reached from outside the docker network.</li>
 * </ul>
 */
@Component
public class EdgeProtectionGlobalFilter implements GlobalFilter, Ordered {

    public static final String USER_EMAIL_HEADER = "X-User-Email";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (isInternalPath(path)) {
            exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            return exchange.getResponse().setComplete();
        }

        if (!request.getHeaders().containsKey(USER_EMAIL_HEADER)) {
            return chain.filter(exchange);
        }

        ServerHttpRequest sanitized = request.mutate()
                .headers(headers -> headers.remove(USER_EMAIL_HEADER))
                .build();
        return chain.filter(exchange.mutate().request(sanitized).build());
    }

    static boolean isInternalPath(String path) {
        if (path == null) {
            return false;
        }
        for (String segment : path.split("/")) {
            if ("internal".equalsIgnoreCase(segment)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
