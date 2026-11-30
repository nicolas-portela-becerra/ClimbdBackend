package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.GymStaffEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GymStaffJPARepository extends JpaRepository<GymStaffEntity, Integer> {

    Optional<GymStaffEntity> findByGymIdAndUserId(Integer gymId, Integer userId);

    List<GymStaffEntity> findByGymId(Integer gymId);

    List<GymStaffEntity> findByUserId(Integer userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update GymStaffEntity s set s.isDeleted = true where s.gymId = :gymId")
    void deleteByGymId(@Param("gymId") Integer gymId);
}
