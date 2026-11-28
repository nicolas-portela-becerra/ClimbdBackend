package com.climbingapp.jwt.utils;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.dto.UserCredentials;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtUserAuthenticationConverterTest {

    private final JwtUserDetailsService userDetailsService = mock(JwtUserDetailsService.class);
    private final JwtUserAuthenticationConverter converter =
            new JwtUserAuthenticationConverter(userDetailsService);

    private static final Jwt JWT =
            Jwt.withTokenValue("tok").header("alg", "HS256").subject("user@x.com").build();

    @Test
    void activeUserBecomesThePrincipal() {
        AuthenticatedUser user = user(true);
        when(userDetailsService.loadUserByUsername("user@x.com")).thenReturn(user);

        AbstractAuthenticationToken authentication = converter.convert(JWT);

        assertTrue(authentication.isAuthenticated());
        assertSame(user, authentication.getPrincipal());
    }

    @Test
    void deletedUserIsRejected() {
        when(userDetailsService.loadUserByUsername("user@x.com"))
                .thenThrow(new UsernameNotFoundException("gone"));
        assertThrows(UsernameNotFoundException.class, () -> converter.convert(JWT));
    }

    @Test
    void disabledUserIsRejected() {
        when(userDetailsService.loadUserByUsername("user@x.com")).thenReturn(user(false));
        assertThrows(DisabledException.class, () -> converter.convert(JWT));
    }

    private static AuthenticatedUser user(boolean active) {
        return new AuthenticatedUser(new UserCredentials(1, "user@x.com", "hash", "USER", active));
    }
}
