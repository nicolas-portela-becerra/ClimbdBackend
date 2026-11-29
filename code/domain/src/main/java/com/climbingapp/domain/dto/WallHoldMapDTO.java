package com.climbingapp.domain.dto;

import java.time.Instant;
import java.util.List;

/**
 * status is NONE, READY or STALE; version is the last save time (null: never mapped); lockedBy is
 * who is editing it now (null: nobody).
 */
public record WallHoldMapDTO(
        Integer wallImageId,
        String status,
        Instant version,
        LockOwner lockedBy,
        List<WallHoldDTO> holds) {

    public record LockOwner(Integer userId, String name) {}
}
