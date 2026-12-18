package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.WallHoldEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface WallHoldJPARepository extends JpaRepository<WallHoldEntity, Integer> {

    long countByIdInAndWallImageId(Collection<Integer> ids, Integer wallImageId);

    List<WallHoldEntity> findByWallImageIdOrderByIdAsc(Integer wallImageId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update WallHoldEntity h set h.isDeleted = true where h.wallImageId = :wallImageId")
    void deleteByWallImageId(@Param("wallImageId") Integer wallImageId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "update WallHoldEntity h set h.isDeleted = true where h.wallImageId in"
                    + " (select w.id from WallImageEntity w where w.gymId = :gymId)")
    void deleteByGymId(@Param("gymId") Integer gymId);
}
