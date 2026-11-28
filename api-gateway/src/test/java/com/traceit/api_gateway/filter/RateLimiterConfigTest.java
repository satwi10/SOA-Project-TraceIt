package com.traceit.api_gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;

import static org.assertj.core.api.Assertions.assertThat;

public class RateLimiterConfigTest {

    @Test
    void ipKeyResolver_ReturnsClientIpWhenPresent() {
        KeyResolver resolver = new RateLimiterConfig().ipKeyResolver();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/tracking/1")
                        .remoteAddress(new InetSocketAddress("10.0.0.42", 8080))
                        .build());

        String key = resolver.resolve(exchange).block();
        assertThat(key).isEqualTo("10.0.0.42");
    }

    @Test
    void ipKeyResolver_ReturnsAnonymousWhenRemoteAddressAbsent() {
        KeyResolver resolver = new RateLimiterConfig().ipKeyResolver();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/tracking/1").build());

        String key = resolver.resolve(exchange).block();
        assertThat(key).isEqualTo("anonymous");
    }
}

