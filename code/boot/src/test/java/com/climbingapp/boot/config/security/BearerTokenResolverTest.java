package com.climbingapp.boot.config.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

class BearerTokenResolverTest {

    private final BearerTokenResolver resolver = WebSecurityConfig.bearerTokenResolver();

    // Regression: an expired access token sent by the frontend must not turn refresh or
    // logout into a 401
    @ParameterizedTest
    @ValueSource(
            strings = {
                "/api/auth/login",
                "/api/auth/register",
                "/api/auth/refresh",
                "/api/auth/logout",
                "/api/auth/oauth/google",
                "/api/auth/activate",
                "/api/auth/resend-activation",
                "/api/users/forgot-password",
                "/api/users/reset-password"
            })
    void tokenIsIgnoredOnPublicAuthPaths(String path) {
        assertNull(resolver.resolve(request(path)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/logout-all", "/api/competitions/1/results"})
    void tokenIsReadOnProtectedPaths(String path) {
        assertEquals("tok", resolver.resolve(request(path)));
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.addHeader("Authorization", "Bearer tok");
        return request;
    }
}
