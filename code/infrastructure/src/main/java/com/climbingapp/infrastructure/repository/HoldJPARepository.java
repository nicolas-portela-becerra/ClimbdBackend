package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.HoldEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HoldJPARepository extends JpaRepository<HoldEntity, Integer> {

    List<HoldEntity> findByBoulderId(Integer boulderId);

    void deleteByBoulderId(Integer boulderId);

    @Modifying(clearAutomatically = true)
    @Query(
            "delete from HoldEntity h where h.boulderId in (select b.id from BoulderEntity b where b.wallImageId = :wallImageId)")
    void deleteByWallImageId(@Param("wallImageId") Integer wallImageId);

    @Modifying(clearAutomatically = true)
    @Query(
            "delete from HoldEntity h where h.boulderId in (select b.id from BoulderEntity b where b.gymId = :gymId)")
    void deleteByGymId(@Param("gymId") Integer gymId);
}
