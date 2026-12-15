package com.iran.ratelimit;

import com.iran.ratelimit.TokenBuckets.Decision;
import com.iran.ratelimit.TokenBuckets.Limit;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;

/**
 * Limits by client IP, before security and controllers run, so a flood of password guesses
 * costs almost nothing (no BCrypt, no database).
 *
 * Tight limits where guessing is the threat (login, invite codes, deleting an account), a
 * generous one for everything else so a family reunion on one Wi-Fi isn't blocked.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@ConditionalOnProperty(name = "iran.rate-limit.enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitFilter extends OncePerRequestFilter {

    record Rule(String name, Predicate<HttpServletRequest> applies, Limit limit) {}

    static Limit perMinutes(int n, int minutes) {
        return new Limit(n, Duration.ofMinutes(minutes).toNanos());
    }

    static boolean post(HttpServletRequest r) {
        return "POST".equals(r.getMethod());
    }

    /** First matching rule wins. */
    static final List<Rule> RULES = List.of(
            new Rule("login", r -> post(r) && r.getRequestURI().equals("/api/v1/auth/login"), perMinutes(10, 1)),
            new Rule("register", r -> post(r) && r.getRequestURI().equals("/api/v1/auth/register"), perMinutes(5, 10)),
            new Rule("refresh", r -> post(r) && r.getRequestURI().equals("/api/v1/auth/refresh"), perMinutes(30, 1)),
            // Looking up or accepting a code: 31^8 codes, but no reason to let anyone try thousands.
            new Rule("invite", r -> r.getRequestURI().startsWith("/api/v1/invites/"), perMinutes(20, 1)),
            new Rule("delete-account", r -> post(r) && r.getRequestURI().equals("/api/v1/me/delete"), perMinutes(5, 10)),
            new Rule("api", r -> r.getRequestURI().startsWith("/api/"), perMinutes(300, 1)));

    private final TokenBuckets buckets = new TokenBuckets();
    private final MeterRegistry meters;

    public RateLimitFilter(MeterRegistry meters) {
        this.meters = meters;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = RULES.stream().filter(r -> r.applies().test(req)).findFirst().orElse(null);
        if (rule == null || "OPTIONS".equals(req.getMethod())) {
            chain.doFilter(req, res);
            return;
        }
        Decision d = buckets.take(rule.name() + ":" + clientIp(req), rule.limit());
        res.setHeader("RateLimit-Limit", String.valueOf(rule.limit().capacity()));
        res.setHeader("RateLimit-Remaining", String.valueOf(d.remaining()));
        if (d.allowed()) {
            chain.doFilter(req, res);
            return;
        }
        meters.counter("iran.rate_limited", "rule", rule.name()).increment();
        res.setStatus(429);
        res.setHeader("Retry-After", String.valueOf(d.retryAfterSeconds()));
        res.setContentType("application/problem+json");
        res.getWriter().write("""
                {"type":"about:blank","title":"Too Many Requests","status":429,\
                "detail":"Too many attempts. Try again in %d seconds."}""".formatted(d.retryAfterSeconds()));
    }

    /**
     * Render's proxy appends the real client address as the LAST X-Forwarded-For entry.
     * Earlier entries come from the client and can be faked, so they are ignored.
     */
    static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String[] parts = xff.split(",");
            return parts[parts.length - 1].trim();
        }
        return req.getRemoteAddr();
    }
}
