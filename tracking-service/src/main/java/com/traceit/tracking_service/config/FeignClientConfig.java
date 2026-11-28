package com.traceit.tracking_service.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeignClientConfig {

    @Value("${gateway.internal.secret:traceit-internal-gateway-secret-2026}")
    private String gatewaySecret;

    @Bean
    public RequestInterceptor correlationIdFeignInterceptor() {
        return (RequestTemplate template) -> {
            String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_HEADER);
            if (correlationId != null) {
                template.header(CorrelationIdFilter.CORRELATION_ID_HEADER, correlationId);
            }
            if (gatewaySecret != null && !gatewaySecret.trim().isEmpty()) {
                template.header("X-Gateway-Secret", gatewaySecret);
            }
        };
    }
}
