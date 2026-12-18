package com.climbingapp.application.service;

import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.repository.OneTimeTokenRepository;
import com.climbingapp.domain.repository.OneTimeTokenRepository.Purpose;
import com.climbingapp.infrastructure.email.EmailApi;
import com.climbingapp.infrastructure.email.EmailException;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    @Autowired private EmailApi emailApi;

    @Autowired private OneTimeTokenRepository oneTimeTokens;

    @Value("${app.links.base-url}")
    private String baseUrl;

    @Async
    public void accountActivation(UserDTO user) {
        String token = oneTimeTokens.issue(user.getId(), Purpose.ACTIVATE_ACCOUNT);
        if (token == null) {
            return;
        }
        try {
            emailApi.sendAccountActivation(user.getEmail(), baseUrl + "/activate#token=" + token);
            log.info("Activation account email sent for user {}", user.getId());
        } catch (EmailException e) {
            log.error("Error sending activation email for user {}", user.getId());
        }
    }

    @Async
    public void resetPassword(UserDTO user) {
        String token = oneTimeTokens.issue(user.getId(), Purpose.RESET_PASSWORD);
        if (token == null) {
            return;
        }
        try {
            emailApi.sendPasswordReset(
                    user.getEmail(), baseUrl + "/reset-password#token=" + token);
            log.info("Reset password email sent for user {}", user.getId());
        } catch (EmailException e) {
            log.error("Error sending password reset email for user {}", user.getId());
        }
    }
}
