package com.iran.ops;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * /actuator/prometheus is for the metrics scraper, not the public. It uses HTTP Basic auth
 * (user "metrics", password $METRICS_TOKEN), which Prometheus and Grafana Alloy support out of
 * the box. Not "Bearer": Spring's JWT filter would try to read any Bearer token as a JWT and
 * reject it. With no token configured the endpoint is simply not found.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class MetricsTokenFilter extends OncePerRequestFilter {

    private final byte[] token;

    public MetricsTokenFilter(@Value("${iran.metrics-token:}") String token) {
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !req.getRequestURI().startsWith("/actuator/prometheus");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        byte[] given = new byte[0];
        if (header != null && header.startsWith("Basic ")) {
            try {
                String decoded = new String(java.util.Base64.getDecoder().decode(header.substring(6).trim()), StandardCharsets.UTF_8);
                if (decoded.startsWith("metrics:")) given = decoded.substring(8).getBytes(StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
                // not valid Base64: treated as no credentials
            }
        }
        // Constant-time comparison: the response time mustn't reveal how much of the token matched.
        if (token.length == 0 || !MessageDigest.isEqual(token, given)) {
            if (token.length > 0) res.setHeader("WWW-Authenticate", "Basic realm=\"metrics\"");
            res.sendError(token.length == 0 ? 404 : 401);
            return;
        }
        chain.doFilter(req, res);
    }
}
