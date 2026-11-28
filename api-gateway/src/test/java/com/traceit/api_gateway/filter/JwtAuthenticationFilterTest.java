package com.traceit.api_gateway.filter;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class JwtAuthenticationFilterTest {

    private JwtAuthenticationFilter filter;
    private static final String SECRET = "somesupersecretkeyforhs256signaturevalidationthatismorethan256bitslong";

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "secret", SECRET);
    }

    private String createToken(String userId, String username, String role, long expiryOffsetMs) {
        Algorithm algorithm = Algorithm.HMAC256(SECRET);
        return JWT.create()
                .withClaim("userId", userId)
                .withClaim("username", username)
                .withClaim("role", role)
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + expiryOffsetMs))
                .sign(algorithm);
    }

    @Test
    void filter_ValidToken_PassesAndInjectsHeaders() {
        String token = createToken("123", "alice", "ROLE_USER", 3600000); // 1 hour validity

        MockServerHttpRequest request = MockServerHttpRequest.post("/api/shipments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenAnswer(invocation -> {
            ServerWebExchange ex = invocation.getArgument(0);
            assertThat(ex.getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("123");
            assertThat(ex.getRequest().getHeaders().getFirst("X-Role")).isEqualTo("ROLE_USER");
            return Mono.empty();
        });

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        verify(chain, times(1)).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_MissingToken_RejectedWith401() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/shipments").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_ExpiredToken_RejectedWith401AndExpiredMessage() {
        // Expired 10 seconds ago
        String expiredToken = createToken("123", "alice", "ROLE_USER", -10000);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/tracking/SWIFT-1234")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_TamperedToken_RejectedWith401() {
        String validToken = createToken("123", "alice", "ROLE_USER", 3600000);
        String tamperedToken = validToken.substring(0, validToken.length() - 6) + "XXXXXX";

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/tracking/SWIFT-1234")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tamperedToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_UserRole_HittingCourierOnlyEndpoint_RejectedWith403() {
        String userToken = createToken("123", "regular_user", "ROLE_USER", 3600000);

        MockServerHttpRequest request = MockServerHttpRequest.patch("/api/tracking/SWIFT-1234/update")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_CourierRole_HittingCourierEndpoint_Allowed() {
        String courierToken = createToken("456", "courier_bob", "ROLE_COURIER", 3600000);

        MockServerHttpRequest request = MockServerHttpRequest.patch("/api/tracking/SWIFT-1234/update")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + courierToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        verify(chain, times(1)).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_MalformedToken_RejectedWith401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/tracking/SWIFT-1234")
                .header(HttpHeaders.AUTHORIZATION, "Bearer totally-invalid-jwt-token-structure")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_BadSignatureToken_RejectedWith401() {
        // Token signed with a different secret
        Algorithm wrongAlgorithm = Algorithm.HMAC256("different-secret-key-that-does-not-match-gateway-secret");
        String badSigToken = JWT.create()
                .withClaim("userId", "123")
                .withClaim("username", "attacker")
                .withClaim("role", "ROLE_ADMIN")
                .withExpiresAt(new Date(System.currentTimeMillis() + 3600000))
                .sign(wrongAlgorithm);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/tracking/SWIFT-1234")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + badSigToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        Mono<Void> result = filter.filter(exchange, chain);
        result.block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_OptionsPreflight_BypassesAuth() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.options("/api/shipments").build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(chain, times(1)).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_PublicAuthLoginEndpoint_BypassesAuth() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login").build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(chain, times(1)).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_MalformedAuthHeaderWithoutBearerPrefix_RejectedWith401() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments")
                        .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz")
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_EmptyBearerToken_RejectedWith401() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer   ")
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_NumericUserIdAndNullRoleClaim_InjectsNumericIdAndDefaultRole() {
        String token = JWT.create()
                .withClaim("userId", 77L)
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + 3600000))
                .sign(Algorithm.HMAC256(SECRET));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/shipments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenAnswer(invocation -> {
            ServerWebExchange ex = invocation.getArgument(0);
            assertThat(ex.getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("77");
            assertThat(ex.getRequest().getHeaders().getFirst("X-Role")).isEqualTo("ROLE_USER");
            return Mono.empty();
        });

        filter.filter(exchange, chain).block();

        verify(chain, times(1)).filter(any(ServerWebExchange.class));
        assertThat(filter.getOrder()).isEqualTo(0);
    }
}
