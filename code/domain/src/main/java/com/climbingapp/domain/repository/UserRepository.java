package com.climbingapp.domain.repository;

import com.climbingapp.domain.dto.UserCredentials;
import com.climbingapp.domain.dto.UserDTO;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface UserRepository {

    UserDTO findByEmail(String email);

    UserCredentials findCredentialsByEmail(String email);

    UserDTO save(UserDTO user);

    UserDTO saveWithPassword(UserDTO user, String passwordHash);

    UserDTO findById(int userId);

    List<UserDTO> findAllById(Collection<Integer> userIds);

    void activateUsers(List<Integer> userId);

    void updatePassword(int userId, String passwordHash, Instant updatedDate);

    void updateDefaultGym(int userId, Integer gymId);

    void clearDefaultGym(int gymId);

    List<UserDTO> findDeactivatedUsers();
}
