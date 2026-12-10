package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.WallImageEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface WallImageJPARepository extends JpaRepository<WallImageEntity, Integer> {

    // List view only needs metadata: skip the image_data/thumbnail blobs.
    @Query(
            """
            SELECT new com.climbingapp.infrastructure.entity.WallImageEntity(w.id, w.gymId, w.wallName, w.mimeType, w.widthPx,
                w.heightPx, w.uploadedBy, w.uploadedDate, w.holdsUpdatedDate, w.holdsLockedBy, w.holdsLockExpires,
                w.hasOriginal)
            FROM WallImageEntity w WHERE w.gymId = :gymId
            """)
    Page<WallImageEntity> findSummariesByGymId(Integer gymId, Pageable pageable);

    @Query(
            """
            SELECT new com.climbingapp.infrastructure.entity.WallImageEntity(w.id, w.gymId, w.wallName, w.mimeType, w.widthPx,
                w.heightPx, w.uploadedBy, w.uploadedDate, w.holdsUpdatedDate, w.holdsLockedBy, w.holdsLockExpires,
                w.hasOriginal)
            FROM WallImageEntity w WHERE w.id = :id
            """)
    Optional<WallImageEntity> findSummaryById(Integer id);

    // Single-blob reads: each image endpoint loads only the column it serves.
    @Query("SELECT w.imageData FROM WallImageEntity w WHERE w.id = :id")
    Optional<byte[]> findImageDataById(@Param("id") Integer id);

    @Query("SELECT w.thumbnail FROM WallImageEntity w WHERE w.id = :id")
    Optional<byte[]> findThumbnailById(@Param("id") Integer id);

    @Query("SELECT w.originalData FROM WallImageEntity w WHERE w.id = :id")
    Optional<byte[]> findOriginalById(@Param("id") Integer id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE WallImageEntity w SET w.holdsUpdatedDate = :date WHERE w.id = :id")
    void updateHoldsUpdatedDate(@Param("id") Integer id, @Param("date") Instant date);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            """
            UPDATE WallImageEntity w SET w.holdsLockedBy = :userId, w.holdsLockExpires = :expires
            WHERE w.id = :id
                AND (w.holdsLockedBy IS NULL
                    OR w.holdsLockedBy = :userId
                    OR w.holdsLockExpires < :now)
            """)
    int acquireHoldsLock(
            @Param("id") Integer id,
            @Param("userId") Integer userId,
            @Param("now") Instant now,
            @Param("expires") Instant expires);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            """
            UPDATE WallImageEntity w SET w.holdsLockedBy = NULL, w.holdsLockExpires = NULL
            WHERE w.id = :id AND w.holdsLockedBy = :userId
            """)
    void releaseHoldsLock(@Param("id") Integer id, @Param("userId") Integer userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update WallImageEntity w set w.isDeleted = true where w.gymId = :gymId")
    void deleteByGymId(@Param("gymId") Integer gymId);
}
