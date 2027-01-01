package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.climbingapp.application.service.EmailService;
import com.climbingapp.domain.dto.GymDTO;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.GymRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository.Purpose;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.infrastructure.entity.enums.Gender;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class UserUseCaseImplTest {

    @Mock private UserRepository userRepository;

    @Mock private GymRepository gymRepository;

    @Mock private PasswordEncoder passwordEncoder;

    @Mock private EmailService emailService;

    @Mock private OneTimeTokenRepository oneTimeTokens;

    @InjectMocks private UserUseCaseImpl userUseCase;

    private static final Instant NOW = Instant.parse("2026-11-20T18:00:00Z");

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(userUseCase, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void registerNormalizesEmailEncodesPasswordAndSavesLocalUser() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(null);
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(userRepository.saveWithPassword(any(UserDTO.class), anyString()))
                .thenAnswer(
                        invocation -> {
                            UserDTO user = invocation.getArgument(0);
                            user.setId(1);
                            return user;
                        });

        UserDTO saved = userUseCase.register("Test", " User@Test.COM ", "password123", Gender.MAN);

        ArgumentCaptor<UserDTO> userCaptor = ArgumentCaptor.forClass(UserDTO.class);
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(userRepository).saveWithPassword(userCaptor.capture(), hashCaptor.capture());
        UserDTO toSave = userCaptor.getValue();
        assertEquals("user@test.com", toSave.getEmail());
        assertEquals("Test", toSave.getName());
        assertEquals("USER", toSave.getRole());
        assertEquals("LOCAL", toSave.getProvider());
        assertEquals(Gender.MAN, toSave.getGender());
        assertEquals("hash", hashCaptor.getValue()); // hash now travels separately
        assertEquals(NOW, toSave.getCreatedDate());
        assertEquals(1, saved.getId());
        verify(emailService).accountActivation(saved);
    }

    @Test
    void registerWithExistingEmailThrowsConflictWithoutRevealingReason() {
        UserDTO existing =
                new UserDTO(
                        1,
                        "user@test.com",
                        "Test",
                        "USER",
                        "LOCAL",
                        null,
                        true,
                        NOW,
                        null,
                        null,
                        null); // no hash
        when(userRepository.findByEmail("user@test.com")).thenReturn(existing);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userUseCase.register("Test", "user@test.com", "password123", Gender.MAN));

        verify(userRepository, never()).saveWithPassword(any(), anyString());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void registerWithoutGenderIsRejectedBeforeSaving() {
        assertThrows(
                IllegalArgumentException.class,
                () -> userUseCase.register("Test", "user@test.com", "password123", null));
        verify(userRepository, never()).saveWithPassword(any(), any());
    }

    @Test
    void requestPasswordResetEmailsOnlyExistingLocalUsers() {
        UserDTO local = new UserDTO();
        local.setEmail("user@test.com");
        local.setProvider("LOCAL");
        UserDTO google = new UserDTO();
        google.setProvider("GOOGLE");
        when(userRepository.findByEmail("user@test.com")).thenReturn(local);
        when(userRepository.findByEmail("google@test.com")).thenReturn(google);
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(null);

        userUseCase.requestPasswordReset(" User@Test.COM ");
        userUseCase.requestPasswordReset("google@test.com");
        userUseCase.requestPasswordReset("unknown@test.com");

        verify(emailService).resetPassword(local);
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void resendActivationEmailsOnlyInactiveUsers() {
        UserDTO inactive = new UserDTO();
        UserDTO active = new UserDTO();
        active.setActive(true);
        when(userRepository.findByEmail("inactive@test.com")).thenReturn(inactive);
        when(userRepository.findByEmail("active@test.com")).thenReturn(active);
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(null);

        userUseCase.resendActivation("inactive@test.com");
        userUseCase.resendActivation("active@test.com");
        userUseCase.resendActivation("unknown@test.com");

        verify(emailService).accountActivation(inactive);
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void activateAccountNeedsAValidToken() {
        when(oneTimeTokens.consume("good", Purpose.ACTIVATE_ACCOUNT)).thenReturn(1);
        when(oneTimeTokens.consume("bad", Purpose.ACTIVATE_ACCOUNT)).thenReturn(null);

        userUseCase.activateAccount("good");
        assertThrows(IllegalArgumentException.class, () -> userUseCase.activateAccount("bad"));

        verify(userRepository).activateUsers(List.of(1));
        verifyNoMoreInteractions(userRepository);
    }

    @Test
    void resetPasswordSavesTheHashAndReturnsTheEmail() {
        UserDTO user = new UserDTO();
        user.setEmail("user@test.com");
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(oneTimeTokens.consume("good", Purpose.RESET_PASSWORD)).thenReturn(1);
        when(userRepository.findById(1)).thenReturn(user);

        assertEquals("user@test.com", userUseCase.resetPassword("good", "password123"));

        verify(userRepository).updatePassword(1, "hash", NOW);
    }

    @Test
    void resetPasswordRejectsBadTokensAndDeletedUsers() {
        when(oneTimeTokens.consume("bad", Purpose.RESET_PASSWORD)).thenReturn(null);
        when(oneTimeTokens.consume("deleted-user", Purpose.RESET_PASSWORD)).thenReturn(2);
        when(userRepository.findById(2)).thenReturn(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> userUseCase.resetPassword("bad", "password123"));
        assertThrows(
                IllegalArgumentException.class,
                () -> userUseCase.resetPassword("deleted-user", "password123"));

        verify(userRepository, never()).updatePassword(anyInt(), any(), any());
    }

    @Test
    void resetPasswordKeepsTheLinkWhenThePasswordIsRejected() {
        when(passwordEncoder.encode(anyString())).thenThrow(new IllegalArgumentException());

        assertThrows(
                IllegalArgumentException.class,
                () -> userUseCase.resetPassword("good", "password123"));

        verify(oneTimeTokens, never()).consume(any(), any());
    }

    @Test
    void setDefaultGymSavesAnExistingGymOrRemovesIt() {
        when(gymRepository.findById(7)).thenReturn(new GymDTO());

        userUseCase.setDefaultGym(1, 7);
        userUseCase.setDefaultGym(1, null);

        verify(userRepository).updateDefaultGym(1, 7);
        verify(userRepository).updateDefaultGym(1, null);
    }

    @Test
    void setDefaultGymRejectsAMissingGym() {
        when(gymRepository.findById(7)).thenReturn(null);

        assertThrows(NotFoundException.class, () -> userUseCase.setDefaultGym(1, 7));

        verify(userRepository, never()).updateDefaultGym(anyInt(), any());
    }
}
