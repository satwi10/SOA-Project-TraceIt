package com.traceit.tracking_service.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeignClientConfig {

    @Bean
    public RequestInterceptor correlationIdFeignInterceptor() {
        return (RequestTemplate template) -> {
            String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_HEADER);
            if (correlationId != null) {
                template.header(CorrelationIdFilter.CORRELATION_ID_HEADER, correlationId);
            }
        };
    }
}
