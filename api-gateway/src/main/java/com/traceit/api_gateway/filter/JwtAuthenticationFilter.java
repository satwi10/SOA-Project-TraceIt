package com.traceit.api_gateway.filter;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.AlgorithmMismatchException;
import com.auth0.jwt.exceptions.JWTDecodeException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.exceptions.SignatureVerificationException;
import com.auth0.jwt.exceptions.TokenExpiredException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.auth0.jwt.interfaces.JWTVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Allow CORS preflight requests through
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        HttpMethod method = exchange.getRequest().getMethod();

        if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register") || path.startsWith("/actuator") || path.startsWith("/fallback")) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || authHeader.trim().isEmpty()) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Missing authorization token.");
        }

        if (!authHeader.startsWith("Bearer ")) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Malformed authorization header. Expected 'Bearer <token>'.");
        }

        String token = authHeader.substring(7).trim();
        if (token.isEmpty()) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Malformed authorization token: token cannot be empty.");
        }

        try {
            Algorithm algorithm = Algorithm.HMAC256(secret);
            JWTVerifier verifier = JWT.require(algorithm).build();
            DecodedJWT jwt = verifier.verify(token);

            String userId = jwt.getClaim("userId").asString();
            if (userId == null) {
                userId = String.valueOf(jwt.getClaim("userId").asLong());
            }
            String role = jwt.getClaim("role").asString();
            if (role == null) {
                role = "ROLE_USER";
            }

            // Role-Based Route Authorization
            // PATCH /api/tracking/**/update requires ROLE_COURIER (or COURIER / ADMIN)
            if (path.matches("^/api/tracking/.+/update$") && HttpMethod.PATCH.equals(method)) {
                if (!hasCourierRole(role)) {
                    return onError(exchange, HttpStatus.FORBIDDEN, "Access Denied: ROLE_COURIER required for telemetry updates.");
                }
            }

            ServerHttpRequest request = exchange.getRequest().mutate()
                    .header("X-User-Id", userId)
                    .header("X-Role", role)
                    .build();

            return chain.filter(exchange.mutate().request(request).build());

        } catch (TokenExpiredException e) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Token has expired: your session has expired, please log in again.");
        } catch (SignatureVerificationException e) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Invalid token signature: token authenticity cannot be verified.");
        } catch (JWTDecodeException | AlgorithmMismatchException e) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Malformed token structure: token format is invalid.");
        } catch (JWTVerificationException e) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Invalid authentication token: " + e.getMessage());
        } catch (Exception e) {
            return onError(exchange, HttpStatus.UNAUTHORIZED, "Authentication failure: " + e.getMessage());
        }
    }

    private boolean hasCourierRole(String role) {
        if (role == null) return false;
        String normalized = role.trim().toUpperCase();
        return normalized.equals("ROLE_COURIER") || normalized.equals("COURIER") 
                || normalized.equals("ROLE_ADMIN") || normalized.equals("ADMIN");
    }

    private Mono<Void> onError(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String path = exchange.getRequest().getURI().getPath();
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        String jsonBody = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                timestamp,
                status.value(),
                status.getReasonPhrase(),
                message.replace("\"", "\\\""),
                path
        );
        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
