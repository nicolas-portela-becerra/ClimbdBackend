package com.climbingapp.domain.repository;

import com.climbingapp.domain.dto.WallHoldDTO;

import java.util.Collection;
import java.util.List;

public interface WallHoldRepository {

    List<WallHoldDTO> findByWallImageId(Integer wallImageId);

    List<WallHoldDTO> saveAll(List<WallHoldDTO> holds);

    long countByIdInAndWallImageId(Collection<Integer> ids, Integer wallImageId);

    void deleteAllById(List<Integer> ids);

    void deleteByWallImageId(Integer wallImageId);

    void deleteByGymId(Integer gymId);
}
