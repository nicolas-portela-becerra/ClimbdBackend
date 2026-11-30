package com.climbingapp.application.repository;

import com.climbingapp.domain.dto.WallHoldDTO;
import com.climbingapp.domain.mapper.WallHoldMapper;
import com.climbingapp.domain.repository.WallHoldRepository;
import com.climbingapp.infrastructure.repository.WallHoldJPARepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public class WallHoldRepositoryImpl implements WallHoldRepository {

    @Autowired private WallHoldJPARepository jpaRepository;

    @Autowired private WallHoldMapper mapper;

    @Override
    public List<WallHoldDTO> findByWallImageId(Integer wallImageId) {
        return mapper.toDtoList(jpaRepository.findByWallImageIdOrderByIdAsc(wallImageId));
    }

    @Override
    public List<WallHoldDTO> saveAll(List<WallHoldDTO> holds) {
        return mapper.toDtoList(jpaRepository.saveAll(mapper.toEntityList(holds)));
    }

    @Override
    public long countByIdInAndWallImageId(Collection<Integer> ids, Integer wallImageId) {
        return jpaRepository.countByIdInAndWallImageId(ids, wallImageId);
    }

    @Override
    public void deleteAllById(List<Integer> ids) {
        jpaRepository.deleteAllById(ids);
    }

    @Override
    public void deleteByWallImageId(Integer wallImageId) {
        jpaRepository.deleteByWallImageId(wallImageId);
    }

    @Override
    public void deleteByGymId(Integer gymId) {
        jpaRepository.deleteByGymId(gymId);
    }
}
