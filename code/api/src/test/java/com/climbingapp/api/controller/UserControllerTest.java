package com.climbingapp.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.climbingapp.domain.dto.UserCredentials;
import com.climbingapp.domain.usecase.UserUseCase;
import com.climbingapp.jwt.utils.AuthenticatedUser;
import com.climbingapp.jwt.utils.RefreshTokenService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock private UserUseCase userUseCase;

    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks private UserController controller;

    @BeforeEach
    void logIn() {
        AuthenticatedUser user =
                new AuthenticatedUser(
                        new UserCredentials(7, "user@test.com", "hash", "USER", true));
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                user, null, user.getAuthorities()));
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deleteCurrentUserRevokesTheSessionsAndDeletesTheLoggedInUser() {
        assertEquals(HttpStatus.NO_CONTENT, controller.deleteCurrentUser().getStatusCode());

        verify(refreshTokenService).revokeAllForUser("user@test.com");
        verify(userUseCase).deleteAccount(7);
    }

    @Test
    void deleteCurrentUserDeletesNothingWhenTheSessionsCantBeRevoked() {
        doThrow(new RedisConnectionFailureException("down"))
                .when(refreshTokenService)
                .revokeAllForUser("user@test.com");

        assertThrows(
                RedisConnectionFailureException.class, () -> controller.deleteCurrentUser());

        verifyNoInteractions(userUseCase);
    }
}
