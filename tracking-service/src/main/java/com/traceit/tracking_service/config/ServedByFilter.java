package com.traceit.tracking_service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;

@Component
public class ServedByFilter extends OncePerRequestFilter {

    public static final String SERVED_BY_HEADER = "X-Served-By";
    private final String instanceHostname;

    public ServedByFilter() {
        this.instanceHostname = resolveHostname();
    }

    private String resolveHostname() {
        String envHost = System.getenv("HOSTNAME");
        if (envHost != null && !envHost.trim().isEmpty()) {
            return envHost.trim();
        }
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "tracking-service-unknown";
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        response.setHeader(SERVED_BY_HEADER, instanceHostname);
        filterChain.doFilter(request, response);
    }
}

