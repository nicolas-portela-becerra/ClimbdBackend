package com.climbingapp.jwt.utils;

import lombok.RequiredArgsConstructor;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Turns a valid access token into the logged-in {@link AuthenticatedUser}. A deleted user
 * (UsernameNotFoundException) or a disabled user ends as 401 through the entry point.
 */
@Component
@RequiredArgsConstructor
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtUserDetailsService jwtUserDetailsService;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        AuthenticatedUser user = jwtUserDetailsService.loadUserByUsername(jwt.getSubject());
        if (!user.isEnabled()) {
            throw new DisabledException("User is disabled");
        }
        return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
    }
}
