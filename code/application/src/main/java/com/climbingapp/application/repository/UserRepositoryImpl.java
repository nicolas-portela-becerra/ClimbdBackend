package com.climbingapp.application.repository;

import com.climbingapp.domain.dto.UserCredentials;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.mapper.UserMapper;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.infrastructure.entity.UserEntity;
import com.climbingapp.infrastructure.repository.UserJPARepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class UserRepositoryImpl implements UserRepository {

    @Autowired private UserJPARepository jpaRepository;

    @Autowired private UserMapper mapper;

    @Override
    public UserDTO findByEmail(String email) {
        UserEntity entity = jpaRepository.findByEmail(email).orElse(null);
        return entity != null ? mapper.toDto(entity) : null;
    }

    @Override
    public UserCredentials findCredentialsByEmail(String email) {
        return jpaRepository.findByEmail(email).map(mapper::toCredentials).orElse(null);
    }

    @Override
    public UserDTO save(UserDTO user) {
        UserEntity entity = mapper.toEntity(user);
        if (entity.getId() != null) {
            jpaRepository
                    .findById(entity.getId())
                    .ifPresent(existing -> entity.setPasswordHash(existing.getPasswordHash()));
        }
        return mapper.toDto(jpaRepository.save(entity));
    }

    @Override
    public UserDTO saveWithPassword(UserDTO user, String passwordHash) {
        UserEntity entity = mapper.toEntity(user);
        entity.setPasswordHash(passwordHash);
        return mapper.toDto(jpaRepository.save(entity));
    }

    @Override
    public List<UserDTO> findAllById(Collection<Integer> userIds) {
        return jpaRepository.findAllById(userIds).stream().map(mapper::toDto).toList();
    }

    @Override
    public UserDTO findById(int userId) {
        UserEntity entity = jpaRepository.findById(userId).orElse(null);
        return entity != null ? mapper.toDto(entity) : null;
    }

    @Override
    public void activateUsers(List<Integer> userIds) {
        jpaRepository.activateUsers(userIds);
    }

    @Override
    public void updatePassword(int userId, String passwordHash, Instant updatedDate) {
        jpaRepository.updatePassword(userId, passwordHash, updatedDate);
    }

    @Override
    public void updateDefaultGym(int userId, Integer gymId) {
        jpaRepository.updateDefaultGym(userId, gymId);
    }

    @Override
    public void clearDefaultGym(int gymId) {
        jpaRepository.clearDefaultGym(gymId);
    }

    @Override
    public List<UserDTO> findDeactivatedUsers() {
        return mapper.toDtoList(jpaRepository.findByActiveFalse());
    }

    @Override
    public void deleteById(int userId) {
        jpaRepository.deleteById(userId);
    }
}
