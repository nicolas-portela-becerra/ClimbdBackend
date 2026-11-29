package com.climbingapp.domain.usecase;

import com.climbingapp.domain.dto.HoldDTO;
import com.climbingapp.domain.dto.WallHoldDTO;
import com.climbingapp.domain.dto.WallHoldMapDTO;

import java.time.Instant;
import java.util.List;

public interface WallHoldUseCase {

    WallHoldMapDTO getMap(Integer wallImageId);

    /**
     * Replaces the whole map, renewing the user's editing lock (or also releasing it). Throws
     * NotFoundException unless the wall is in the gym, and ConflictException when someone else
     * holds the lock.
     */
    WallHoldMapDTO saveMap(
            Integer wallImageId,
            Integer gymId,
            List<WallHoldDTO> holds,
            Integer userId,
            boolean release);

    /**
     * Takes or renews the editing lock; returns when it expires. Throws ConflictException when
     * someone else holds it. Nobody can take a live lock.
     */
    Instant lock(Integer wallImageId, Integer gymId, Integer userId);

    /** Releases the editing lock if the user holds it. */
    void unlock(Integer wallImageId, Integer gymId, Integer userId);

    /** Throws IllegalArgumentException unless every wallHoldId belongs to the wall. */
    void requireHoldsInWall(List<HoldDTO> holds, Integer wallImageId);
}
