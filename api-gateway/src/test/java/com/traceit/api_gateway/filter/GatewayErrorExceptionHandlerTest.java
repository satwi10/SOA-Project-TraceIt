package com.traceit.api_gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class GatewayErrorExceptionHandlerTest {

    private GatewayErrorExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GatewayErrorExceptionHandler();
    }

    @Test
    void handle_ResponseStatusNotFound_ReturnsJson404() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/unknown/route").build());

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND, "No static resource")).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body)
                .contains("\"status\":404")
                .contains("\"error\":\"Not Found\"")
                .contains("The requested resource or gateway route was not found: /api/unknown/route");
    }

    @Test
    void handle_ResponseStatusBadGatewayWithReason_ReturnsJson502WithReason() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/tracking/123").build());

        handler.handle(exchange, new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Upstream refused")).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body)
                .contains("\"status\":502")
                .contains("\"message\":\"Upstream refused\"");
    }

    @Test
    void handle_ResponseStatusWithoutReason_FallsBackToReasonPhrase() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments").build());

        handler.handle(exchange, new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body)
                .contains("\"status\":503")
                .contains("\"message\":\"Service Unavailable\"");
    }

    @Test
    void handle_GenericRuntimeException_ReturnsJson500() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments").build());

        handler.handle(exchange, new RuntimeException("Unexpected failure")).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body)
                .contains("\"status\":500")
                .contains("\"error\":\"Internal Server Error\"")
                .contains("An internal server error occurred.");
    }

    @Test
    void handle_AlreadyCommittedResponse_PropagatesError() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments").build());
        exchange.getResponse().writeWith(reactor.core.publisher.Mono.just(
                exchange.getResponse().bufferFactory().wrap("partial".getBytes(StandardCharsets.UTF_8)))).block();
        exchange.getResponse().setComplete().block();

        RuntimeException ex = new RuntimeException("Late error");
        assertThatThrownBy(() -> handler.handle(exchange, ex).block())
                .isSameAs(ex);
    }
}

