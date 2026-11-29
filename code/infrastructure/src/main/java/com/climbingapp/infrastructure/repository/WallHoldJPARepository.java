package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.WallHoldEntity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface WallHoldJPARepository extends JpaRepository<WallHoldEntity, Integer> {

    long countByIdInAndWallImageId(Collection<Integer> ids, Integer wallImageId);

    List<WallHoldEntity> findByWallImageIdOrderByIdAsc(Integer wallImageId);
}
