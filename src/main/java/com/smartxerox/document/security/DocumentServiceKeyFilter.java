package com.smartxerox.document.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class DocumentServiceKeyFilter extends OncePerRequestFilter {
    private static final String HEADER = "X-Document-Service-Key";
    private final String configuredKey;

    public DocumentServiceKeyFilter(String configuredKey) {
        this.configuredKey = configuredKey == null ? "" : configuredKey;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "GET".equals(request.getMethod()) && "/health".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                   FilterChain chain) throws ServletException, IOException {
        if (configuredKey.isBlank()) {
            response.setStatus(503);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":503,\"message\":\"Document service key is not configured\"}");
            return;
        }
        String supplied = request.getHeader(HEADER);
        boolean valid = supplied != null && MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            response.setStatus(401);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":401,\"message\":\"Valid document service key required\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
