package com.traceit.api_gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class TrackingRateLimiterGatewayFilterFactoryTest {

    private TrackingRateLimiterGatewayFilterFactory factory;

    @BeforeEach
    void setUp() {
        factory = new TrackingRateLimiterGatewayFilterFactory();
    }

    @Test
    void rateLimiter_AllowsRequestsWithinBurstLimit() {
        TrackingRateLimiterGatewayFilterFactory.Config config = new TrackingRateLimiterGatewayFilterFactory.Config();
        config.setReplenishRate(5);
        config.setBurstCapacity(5);

        GatewayFilter filter = factory.apply(config);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/tracking/SWIFT-TEST")
                .remoteAddress(new InetSocketAddress("192.168.1.50", 12345))
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // 1st request should succeed
        filter.filter(exchange, chain).block();
        verify(chain, times(1)).filter(any(ServerWebExchange.class));
    }

    @Test
    void rateLimiter_RejectsWhenExceedingBurstCapacityWith429() {
        TrackingRateLimiterGatewayFilterFactory.Config config = new TrackingRateLimiterGatewayFilterFactory.Config();
        config.setReplenishRate(1);
        config.setBurstCapacity(2);

        GatewayFilter filter = factory.apply(config);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        InetSocketAddress remoteAddr = new InetSocketAddress("192.168.1.99", 54321);

        // Consume 2 allowed tokens
        MockServerWebExchange ex1 = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tracking/SWIFT-1").remoteAddress(remoteAddr).build());
        filter.filter(ex1, chain).block();

        MockServerWebExchange ex2 = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tracking/SWIFT-2").remoteAddress(remoteAddr).build());
        filter.filter(ex2, chain).block();

        // 3rd rapid request should be blocked with 429 Too Many Requests
        MockServerWebExchange ex3 = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tracking/SWIFT-3").remoteAddress(remoteAddr).build());
        filter.filter(ex3, chain).block();

        assertThat(ex3.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verify(chain, times(2)).filter(any(ServerWebExchange.class));
    }
}
