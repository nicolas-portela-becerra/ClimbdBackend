package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.HoldEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface HoldJPARepository extends JpaRepository<HoldEntity, Integer> {

    List<HoldEntity> findByBoulderId(Integer boulderId);

    void deleteByBoulderId(Integer boulderId);

    // Bulk JPQL delete bypasses @SQLDelete, so the rows are really removed.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HoldEntity h where h.boulderId = :boulderId")
    void hardDeleteByBoulderId(@Param("boulderId") Integer boulderId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "update HoldEntity h set h.isDeleted = true where h.boulderId in (select b.id from BoulderEntity b where b.wallImageId = :wallImageId)")
    void deleteByWallImageId(@Param("wallImageId") Integer wallImageId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "update HoldEntity h set h.isDeleted = true where h.boulderId in (select b.id from BoulderEntity b where b.gymId = :gymId)")
    void deleteByGymId(@Param("gymId") Integer gymId);

    /** Unlinks boulder holds from removed wall holds, so they fall back to their circle. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HoldEntity h set h.wallHoldId = null where h.wallHoldId in :wallHoldIds")
    void clearWallHoldIds(@Param("wallHoldIds") Collection<Integer> wallHoldIds);
}
