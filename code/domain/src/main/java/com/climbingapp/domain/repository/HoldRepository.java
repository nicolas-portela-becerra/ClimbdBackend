package com.climbingapp.domain.repository;

import com.climbingapp.domain.dto.HoldDTO;

import java.util.Collection;
import java.util.List;

public interface HoldRepository {

    List<HoldDTO> findByBoulderIdOrderBySequenceOrder(Integer boulderId);

    List<HoldDTO> saveAll(List<HoldDTO> holds);

    void deleteByBoulderId(Integer boulderId);

    /** Really removes the rows: for holds replaced by an update, which nothing needs to keep. */
    void hardDeleteByBoulderId(Integer boulderId);

    void deleteByWallImageId(Integer wallImageId);

    void deleteByGymId(Integer gymId);

    /** Unlinks boulder holds from removed wall holds, so they fall back to their circle. */
    void clearWallHoldIds(Collection<Integer> wallHoldIds);
}
