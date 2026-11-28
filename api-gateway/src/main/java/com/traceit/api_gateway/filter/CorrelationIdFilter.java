package com.traceit.api_gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    public static final String GATEWAY_SECRET_HEADER = "X-Gateway-Secret";

    @Value("${gateway.internal.secret:traceit-internal-gateway-secret-2026}")
    private String gatewaySecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String correlationId = request.getHeaders().getFirst(CORRELATION_ID_HEADER);

        if (correlationId == null || correlationId.trim().isEmpty()) {
            correlationId = UUID.randomUUID().toString();
        }

        log.info("[GATEWAY] Inbound request: {} {} [correlationId: {}]", request.getMethod(), request.getURI().getPath(), correlationId);

        ServerHttpRequest.Builder requestBuilder = request.mutate()
                .header(CORRELATION_ID_HEADER, correlationId);

        if (gatewaySecret != null && !gatewaySecret.trim().isEmpty()) {
            requestBuilder.headers(headers -> headers.set(GATEWAY_SECRET_HEADER, gatewaySecret));
        }

        ServerHttpRequest mutatedRequest = requestBuilder.build();

        // Mutate exchange so downstream filters (and responses) retain the header
        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(mutatedRequest)
                .build();

        mutatedExchange.getResponse().getHeaders().add(CORRELATION_ID_HEADER, correlationId);

        return chain.filter(mutatedExchange);
    }

    @Override
    public int getOrder() {
        return -100; // Run before authentication and other global filters
    }
}
