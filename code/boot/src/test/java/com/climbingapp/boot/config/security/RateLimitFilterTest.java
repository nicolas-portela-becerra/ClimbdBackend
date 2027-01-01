package com.climbingapp.boot.config.security;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

class RateLimitFilterTest {

    private RateLimitFilter filter = new RateLimitFilter();

    @Test
    void allowsUpToTenRequestsPerMinuteThenRejectsWith429() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/auth/login");
        when(request.getRemoteAddr()).thenReturn("10.0.0.1");

        StringWriter body = new StringWriter();
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 10; i++) {
            filter.doFilterInternal(request, response, chain);
        }
        verify(chain, times(10)).doFilter(request, response);

        filter.doFilterInternal(request, response, chain);

        // 11th request within the window is rejected, chain not invoked again
        verify(chain, times(10)).doFilter(request, response);
        verify(response).setStatus(429);
        assertTrue(body.toString().contains("Too many requests"));
    }

    @Test
    void separateClientsHaveSeparateBuckets() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        for (int i = 0; i < 10; i++) {
            filter.doFilterInternal(requestFor("10.0.0.1"), response, chain);
        }
        // A different IP is still allowed after the first one exhausted its bucket
        filter.doFilterInternal(requestFor("10.0.0.2"), response, chain);

        verify(chain, times(11))
                .doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void spoofedForwardedForDoesNotGrantFreshBuckets() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        for (int i = 0; i < 11; i++) {
            HttpServletRequest request = requestFor("10.0.0.1");
            org.mockito.Mockito.lenient()
                    .when(request.getHeader("X-Forwarded-For"))
                    .thenReturn("1.2.3." + i);
            filter.doFilterInternal(request, response, chain);
        }

        verify(chain, times(10))
                .doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(response).setStatus(429);
    }

    @Test
    void refreshHasItsOwnLargerLimit() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        // An exhausted login limit doesn't block refreshes from the same IP
        for (int i = 0; i < 11; i++) {
            filter.doFilterInternal(requestFor("10.0.0.1"), response, chain);
        }
        verify(response, times(1)).setStatus(429);

        HttpServletRequest refresh = requestFor("10.0.0.1", "/api/auth/refresh");
        for (int i = 0; i < RateLimitFilter.REFRESH_CAPACITY; i++) {
            filter.doFilterInternal(refresh, response, chain);
        }
        verify(chain, times(RateLimitFilter.REFRESH_CAPACITY)).doFilter(refresh, response);
    }

    @Test
    void refreshIsStillLimited() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        // Well past the limit, so tokens refilled while the test runs don't matter
        HttpServletRequest refresh = requestFor("10.0.0.1", "/api/auth/refresh");
        for (int i = 0; i < RateLimitFilter.REFRESH_CAPACITY * 2; i++) {
            filter.doFilterInternal(refresh, response, chain);
        }

        verify(response, org.mockito.Mockito.atLeastOnce()).setStatus(429);
    }

    @Test
    void idleBucketsArePrunedOnceTrackingLimitIsExceeded() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        // Exhaust one client so its bucket is not idle and must survive pruning.
        for (int i = 0; i < 11; i++) {
            filter.doFilterInternal(requestFor("10.0.0.1"), response, chain);
        }
        // Partly used, but with more tokens left than the login capacity: not idle either.
        for (int i = 0; i < 20; i++) {
            filter.doFilterInternal(requestFor("10.0.0.1", "/api/auth/refresh"), response, chain);
        }
        java.util.Map<?, ?> buckets =
                (java.util.Map<?, ?>)
                        org.springframework.test.util.ReflectionTestUtils.getField(
                                filter, "buckets");
        // Simulate many idle clients (full buckets) without 10k mocked requests.
        for (int i = 0; i <= RateLimitFilter.MAX_TRACKED_CLIENTS; i++) {
            ((java.util.Map<String, Object>) buckets)
                    .put(
                            "idle-" + i,
                            io.github.bucket4j.Bucket.builder()
                                    .addLimit(
                                            l ->
                                                    l.capacity(10)
                                                            .refillGreedy(
                                                                    10,
                                                                    java.time.Duration.ofMinutes(
                                                                            1)))
                                    .build());
        }

        filter.doFilterInternal(requestFor("10.0.0.2"), response, chain);

        assertTrue(buckets.size() <= 3, "idle buckets should be pruned, size=" + buckets.size());
        assertTrue(buckets.containsKey("10.0.0.1"), "active bucket must keep its state");
        assertTrue(
                buckets.containsKey("refresh:10.0.0.1"),
                "active refresh bucket must keep its state");
    }

    @Test
    void doesNotFilterNonAuthEndpoints() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/gyms");

        assertTrue(filter.shouldNotFilter(request));
    }

    private HttpServletRequest requestFor(String ip) {
        return requestFor(ip, "/api/auth/login");
    }

    private HttpServletRequest requestFor(String ip, String uri) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn(uri);
        when(request.getRemoteAddr()).thenReturn(ip);
        return request;
    }
}
