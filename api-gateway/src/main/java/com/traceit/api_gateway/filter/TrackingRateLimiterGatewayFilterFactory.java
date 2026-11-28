package com.traceit.api_gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class TrackingRateLimiterGatewayFilterFactory extends AbstractGatewayFilterFactory<TrackingRateLimiterGatewayFilterFactory.Config> {

    private static final Logger log = LoggerFactory.getLogger(TrackingRateLimiterGatewayFilterFactory.class);

    // In-memory token bucket / sliding window per client Key (IP or User)
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public TrackingRateLimiterGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String clientIp = exchange.getRequest().getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "anonymous";

            TokenBucket bucket = buckets.computeIfAbsent(clientIp, k -> new TokenBucket(config.getReplenishRate(), config.getBurstCapacity()));

            if (!bucket.tryConsume()) {
                log.warn("[RATE LIMIT EXCEEDED] High-frequency tracking request rate limit exceeded for client: {} (Burst: {}, Rate: {} req/s)",
                        clientIp, config.getBurstCapacity(), config.getReplenishRate());
                
                ServerHttpResponse response = exchange.getResponse();
                response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                response.getHeaders().add("Retry-After", "1");
                
                String path = exchange.getRequest().getURI().getPath();
                String timestamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
                String jsonBody = "{\"timestamp\":\"" + timestamp + "\",\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Tracking request rate limit exceeded. Max " 
                        + config.getReplenishRate() + " requests/sec allowed. Please throttle polling interval.\",\"path\":\"" + path + "\"}";
                byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
                DataBuffer buffer = response.bufferFactory().wrap(bytes);
                return response.writeWith(Mono.just(buffer));
            }

            return chain.filter(exchange);
        };
    }

    public static class Config {
        private int replenishRate = 10; // 10 tokens per second
        private int burstCapacity = 20;  // 20 token burst limit

        public int getReplenishRate() { return replenishRate; }
        public void setReplenishRate(int replenishRate) { this.replenishRate = replenishRate; }
        public int getBurstCapacity() { return burstCapacity; }
        public void setBurstCapacity(int burstCapacity) { this.burstCapacity = burstCapacity; }
    }

    private static class TokenBucket {
        private final int capacity;
        private final int refillRatePerSecond;
        private double tokens;
        private long lastRefillTimestamp;

        public TokenBucket(int refillRatePerSecond, int capacity) {
            this.refillRatePerSecond = refillRatePerSecond;
            this.capacity = capacity;
            this.tokens = capacity;
            this.lastRefillTimestamp = System.currentTimeMillis();
        }

        public synchronized boolean tryConsume() {
            refill();
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return true;
            }
            return false;
        }

        private void refill() {
            long now = System.currentTimeMillis();
            double secondsPassed = (now - lastRefillTimestamp) / 1000.0;
            if (secondsPassed > 0) {
                tokens = Math.min(capacity, tokens + (secondsPassed * refillRatePerSecond));
                lastRefillTimestamp = now;
            }
        }
    }
}
