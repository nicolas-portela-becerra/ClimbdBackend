package com.climbingapp.api.controller;

import com.climbingapp.api.dto.ActivateUsers200Response;
import com.climbingapp.api.dto.CurrentUserResponse;
import com.climbingapp.api.dto.DeactivatedUsersResponse;
import com.climbingapp.api.dto.DefaultGymRequest;
import com.climbingapp.api.dto.EmailRequest;
import com.climbingapp.api.dto.ResetPasswordRequest;
import com.climbingapp.api.mapper.ApiDtoMapper;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.domain.usecase.GymUseCase;
import com.climbingapp.domain.usecase.UserUseCase;
import com.climbingapp.jwt.utils.AuthenticatedUser;
import com.climbingapp.jwt.utils.RefreshTokenService;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
public class UserController implements UsersApi {

    @Autowired private UserUseCase userUseCase;

    @Autowired private UserRepository userRepository;

    @Autowired private GymUseCase gymUseCase;

    @Autowired private ApiDtoMapper mapper;

    @Autowired private RefreshTokenService refreshTokenService;

    @Override
    public ResponseEntity<CurrentUserResponse> getCurrentUser() {
        UserDTO user = userRepository.findById(AuthenticatedUser.current().getId());
        if (user == null) {
            throw new NotFoundException("Authenticated user does not exist.");
        }
        return ResponseEntity.ok(
                new CurrentUserResponse()
                        .user(mapper.toUserDto(user))
                        .gymRoles(mapper.toApiGymRoles(gymUseCase.getGymRoles(user.getId()))));
    }

    @Override
    public ResponseEntity<Void> deleteCurrentUser() {
        AuthenticatedUser user = AuthenticatedUser.current();
        // First: if Redis is down nothing is deleted, and the user can try again
        refreshTokenService.revokeAllForUser(user.getUsername());
        userUseCase.deleteAccount(user.getId());
        log.info("Account deleted: {}", user.getId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> setDefaultGym(DefaultGymRequest defaultGymRequest) {
        userUseCase.setDefaultGym(
                AuthenticatedUser.current().getId(), defaultGymRequest.getGymId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> forgotPassword(EmailRequest emailRequest) {
        userUseCase.requestPasswordReset(emailRequest.getEmail());
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> resetPassword(ResetPasswordRequest resetPasswordRequest) {
        String email =
                userUseCase.resetPassword(
                        resetPasswordRequest.getToken(), resetPasswordRequest.getPassword());
        refreshTokenService.revokeAllForUser(email);
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ActivateUsers200Response> activateUsers(List<Integer> requestBody) {
        try {
            userUseCase.activateUsers(requestBody);
            ActivateUsers200Response response = new ActivateUsers200Response();
            response.setMessage("Users activated");
            log.info("Activated users: {}", requestBody);
            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Failed to activate users: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DeactivatedUsersResponse> getDeactivated() {
        try {
            DeactivatedUsersResponse response = new DeactivatedUsersResponse();
            response.setUsers(mapper.toUserDtos(userUseCase.getDeactivatedUsers()));
            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Failed to fetch deactivated users: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
