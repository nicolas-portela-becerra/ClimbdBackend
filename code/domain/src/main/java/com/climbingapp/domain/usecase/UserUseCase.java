package com.climbingapp.domain.usecase;

import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.infrastructure.entity.enums.Gender;

import java.util.List;

public interface UserUseCase {

    UserDTO register(String name, String email, String rawPassword, Gender gender);

    List<UserDTO> getDeactivatedUsers();

    void activateUsers(List<Integer> userId);

    void resendActivation(String email);

    void activateAccount(String token);

    void requestPasswordReset(String email);

    /** Returns the user's email, so the caller can revoke their refresh tokens. */
    String resetPassword(String token, String rawPassword);

    void setDefaultGym(int userId, Integer gymId);

    /** Deletes the user and their personal data. Boulders and stored rankings stay. */
    void deleteAccount(int userId);
}
