package com.climbingapp.domain.repository;

import com.climbingapp.domain.dto.WallImageDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface WallImageRepository {

    WallImageDTO findById(Integer id);

    WallImageDTO findSummaryById(Integer id);

    byte[] findImageDataById(Integer id);

    byte[] findThumbnailById(Integer id);

    byte[] findOriginalById(Integer id);

    void updateHoldsUpdatedDate(Integer id, Instant date);

    /** False when someone else holds a lock that expires after {@code now}. */
    boolean acquireHoldsLock(Integer id, Integer userId, Instant now, Instant expires);

    /** Releases the lock only if the user holds it. */
    void releaseHoldsLock(Integer id, Integer userId);

    Page<WallImageDTO> findByGymId(Integer gymId, Pageable pageable);

    WallImageDTO save(WallImageDTO wallImage);

    void deleteById(Integer id);

    void deleteByGymId(Integer gymId);
}
