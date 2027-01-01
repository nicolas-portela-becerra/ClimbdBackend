package com.climbingapp.application.usecase;

import com.climbingapp.application.service.EmailService;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.GymRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository.Purpose;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.domain.usecase.UserUseCase;
import com.climbingapp.infrastructure.entity.enums.Gender;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class UserUseCaseImpl implements UserUseCase {

    private static final String INVALID_LINK = "This link is invalid or has expired";

    @Autowired private UserRepository userRepository;

    @Autowired private GymRepository gymRepository;

    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private Clock clock;

    @Autowired private EmailService emailService;

    @Autowired private OneTimeTokenRepository oneTimeTokens;

    @Override
    public UserDTO register(String name, String email, String rawPassword, Gender gender) {
        if (gender == null) {
            throw new IllegalArgumentException("Gender is required to sign up.");
        }
        String normalizedEmail = normalize(email);
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw new DataIntegrityViolationException("Duplicate registration");
        }
        UserDTO newUser = buildUser(name, normalizedEmail);
        newUser.setGender(gender);
        UserDTO saved =
                userRepository.saveWithPassword(newUser, passwordEncoder.encode(rawPassword));
        emailService.accountActivation(saved);
        return saved;
    }

    @Override
    public List<UserDTO> getDeactivatedUsers() {
        return userRepository.findDeactivatedUsers();
    }

    @Override
    public void activateUsers(List<Integer> userId) {
        userRepository.activateUsers(userId);
    }

    @Override
    public void resendActivation(String email) {
        UserDTO user = userRepository.findByEmail(normalize(email));
        if (user != null && !user.isActive()) {
            emailService.accountActivation(user);
        }
    }

    @Override
    public void activateAccount(String token) {
        Integer userId = oneTimeTokens.consume(token, Purpose.ACTIVATE_ACCOUNT);
        if (userId == null) {
            throw new IllegalArgumentException(INVALID_LINK);
        }
        userRepository.activateUsers(List.of(userId));
    }

    @Override
    public void requestPasswordReset(String email) {
        UserDTO user = userRepository.findByEmail(normalize(email));
        // OAuth users have no password. Silent, so the caller can't tell which emails exist
        if (user != null && "LOCAL".equals(user.getProvider())) {
            emailService.resetPassword(user);
        }
    }

    @Override
    public String resetPassword(String token, String rawPassword) {
        // Before consuming: the encoder rejects passwords over 72 bytes, which must not use the
        // link
        String passwordHash = passwordEncoder.encode(rawPassword);
        Integer userId = oneTimeTokens.consume(token, Purpose.RESET_PASSWORD);
        UserDTO user = userId == null ? null : userRepository.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException(INVALID_LINK);
        }

        userRepository.updatePassword(userId, passwordHash, Instant.now(clock));
        return user.getEmail();
    }

    @Override
    public void setDefaultGym(int userId, Integer gymId) {
        if (gymId != null && gymRepository.findById(gymId) == null) {
            throw new NotFoundException("Gym with id " + gymId + " does not exist.");
        }
        userRepository.updateDefaultGym(userId, gymId);
    }

    @Override
    public void deleteAccount(int userId) {
        userRepository.deleteById(userId);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }

    private UserDTO buildUser(String name, String normalizedEmail) {
        UserDTO newUser = new UserDTO();
        newUser.setEmail(normalizedEmail);
        newUser.setName(name);
        newUser.setRole("USER");
        newUser.setProvider("LOCAL");
        newUser.setCreatedDate(Instant.now(clock));
        return newUser;
    }
}
