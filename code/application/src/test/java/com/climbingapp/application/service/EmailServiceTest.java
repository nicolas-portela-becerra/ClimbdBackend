package com.climbingapp.application.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.repository.OneTimeTokenRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository.Purpose;
import com.climbingapp.infrastructure.email.EmailApi;
import com.climbingapp.infrastructure.email.EmailException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock private EmailApi emailApi;

    @Mock private OneTimeTokenRepository oneTimeTokens;

    @InjectMocks private EmailService emailService;

    private final UserDTO user = new UserDTO();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "baseUrl", "https://app.test");
        user.setId(1);
        user.setEmail("user@test.com");
    }

    @Test
    void eachEmailLinksToItsOwnPage() {
        when(oneTimeTokens.issue(1, Purpose.ACTIVATE_ACCOUNT)).thenReturn("a");
        when(oneTimeTokens.issue(1, Purpose.RESET_PASSWORD)).thenReturn("r");

        emailService.accountActivation(user);
        emailService.resetPassword(user);

        verify(emailApi)
                .sendAccountActivation("user@test.com", "https://app.test/activate#token=a");
        verify(emailApi)
                .sendPasswordReset("user@test.com", "https://app.test/reset-password#token=r");
    }

    @Test
    void nothingIsSentDuringTheCooldown() {
        emailService.accountActivation(user);
        emailService.resetPassword(user);

        verifyNoInteractions(emailApi);
    }

    @Test
    void aFailedSendIsSwallowed() {
        when(oneTimeTokens.issue(1, Purpose.RESET_PASSWORD)).thenReturn("r");
        when(emailApi.sendPasswordReset(any(), any())).thenThrow(new EmailException("down", null));

        assertDoesNotThrow(() -> emailService.resetPassword(user));
    }
}
