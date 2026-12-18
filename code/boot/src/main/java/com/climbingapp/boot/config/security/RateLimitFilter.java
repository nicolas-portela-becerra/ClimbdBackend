package com.climbingapp.boot.config.security;

import com.climbingapp.api.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.github.bucket4j.Bucket;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> RATE_LIMITED_PATHS =
            Set.of(
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/refresh",
                    "/api/auth/activate",
                    "/api/auth/resend-activation",
                    "/api/users/forgot-password",
                    "/api/users/reset-password");

    private static final int CAPACITY = 10;

    private static final Duration REFILL_PERIOD = Duration.ofMinutes(1);

    static final int MAX_TRACKED_CLIENTS = 1000;

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !RATE_LIMITED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // Real client IP; behind a proxy Tomcat resolves it (server.forward-headers-strategy).
        String clientKey = request.getRemoteAddr();
        if (buckets.size() > MAX_TRACKED_CLIENTS) {
            // A full bucket has been idle for a whole refill period, same as a new one.
            buckets.values().removeIf(b -> b.getAvailableTokens() >= CAPACITY);
        }
        Bucket bucket = buckets.computeIfAbsent(clientKey, key -> newBucket());
        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            log.warn("Rate limit exceeded for client {} on {}", clientKey, request.getRequestURI());
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse body =
                    new ErrorResponse()
                            .message("Too many requests — please try again later")
                            .status(429);
            response.getWriter().write(objectMapper.writeValueAsString(body));
        }
    }

    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(CAPACITY).refillGreedy(CAPACITY, REFILL_PERIOD))
                .build();
    }
}
