package com.climbingapp.boot.config.security;

import com.climbingapp.jwt.utils.JwtAuthenticationEntryPoint;
import com.climbingapp.jwt.utils.JwtUserAuthenticationConverter;
import com.climbingapp.jwt.utils.TokenManager;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class WebSecurityConfig {

    private static final String[] PUBLIC_AUTH_PATHS = {
        "/api/auth/login",
        "/api/auth/register",
        "/api/auth/refresh",
        "/api/auth/logout",
        "/api/auth/oauth/**",
        "/api/auth/activate",
        "/api/auth/resend-activation",
        "/api/users/forgot-password",
        "/api/users/reset-password"
    };

    @Autowired private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @Autowired private TokenManager tokenManager;

    @Autowired private JwtUserAuthenticationConverter jwtUserAuthenticationConverter;

    @Autowired private RateLimitFilter rateLimitFilter;

    @Autowired private ResultSubmissionRateLimitFilter resultSubmissionRateLimitFilter;

    @Value("${app.cors.allowed-origins:}")
    private String[] allowedOrigins;

    @Bean
    protected PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * Checks disabled/locked only after the password matched, so a wrong password gets the same 401
     * for unknown and deactivated accounts and can't be used to enumerate emails.
     */
    @Bean
    public DaoAuthenticationProvider authenticationProvider(UserDetailsService userDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        provider.setPreAuthenticationChecks(user -> {});
        provider.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        return provider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(
                        request ->
                                request.requestMatchers(PUBLIC_AUTH_PATHS)
                                        .permitAll()
                                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        exception ->
                                exception.authenticationEntryPoint(jwtAuthenticationEntryPoint))
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(
                        oauth ->
                                oauth.bearerTokenResolver(bearerTokenResolver())
                                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                                        .jwt(
                                                jwt ->
                                                        jwt.decoder(tokenManager::decodeAccessToken)
                                                                .jwtAuthenticationConverter(
                                                                        jwtUserAuthenticationConverter)))
                .addFilterBefore(rateLimitFilter, SecurityContextHolderFilter.class)
                // Needs the authenticated user, so it must run after the bearer token filter
                .addFilterAfter(
                        resultSubmissionRateLimitFilter, BearerTokenAuthenticationFilter.class)
                .build();
    }

    /**
     * The frontend sends the access token on every call. On the public auth endpoints an expired
     * token must be ignored, not answered with 401, or refresh and logout would break.
     */
    static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        RequestMatcher publicPaths =
                new OrRequestMatcher(
                        Arrays.stream(PUBLIC_AUTH_PATHS)
                                .<RequestMatcher>map(
                                        PathPatternRequestMatcher.withDefaults()::matcher)
                                .toList());
        return request -> publicPaths.matches(request) ? null : resolver.resolve(request);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of(allowedOrigins));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
            RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
