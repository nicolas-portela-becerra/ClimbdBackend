package com.climbingapp.application.repository;

import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.mapper.WallImageMapper;
import com.climbingapp.domain.repository.WallImageRepository;
import com.climbingapp.infrastructure.entity.WallImageEntity;
import com.climbingapp.infrastructure.repository.WallImageJPARepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public class WallImageRepositoryImpl implements WallImageRepository {

    @Autowired private WallImageJPARepository jpaRepository;

    @Autowired private WallImageMapper mapper;

    @Override
    public WallImageDTO findById(Integer id) {
        return jpaRepository.findById(id).map(mapper::toDto).orElse(null);
    }

    @Override
    public WallImageDTO findSummaryById(Integer id) {
        return jpaRepository.findSummaryById(id).map(mapper::toDto).orElse(null);
    }

    @Override
    public byte[] findImageDataById(Integer id) {
        return jpaRepository.findImageDataById(id).orElse(null);
    }

    @Override
    public byte[] findThumbnailById(Integer id) {
        return jpaRepository.findThumbnailById(id).orElse(null);
    }

    @Override
    public byte[] findOriginalById(Integer id) {
        return jpaRepository.findOriginalById(id).orElse(null);
    }

    @Override
    public void updateHoldsUpdatedDate(Integer id, Instant date) {
        jpaRepository.updateHoldsUpdatedDate(id, date);
    }

    @Override
    public boolean acquireHoldsLock(Integer id, Integer userId, Instant now, Instant expires) {
        return jpaRepository.acquireHoldsLock(id, userId, now, expires) == 1;
    }

    @Override
    public void releaseHoldsLock(Integer id, Integer userId) {
        jpaRepository.releaseHoldsLock(id, userId);
    }

    @Override
    public Page<WallImageDTO> findByGymId(Integer gymId, Pageable pageable) {
        return jpaRepository.findSummariesByGymId(gymId, pageable).map(mapper::toDto);
    }

    @Override
    public WallImageDTO save(WallImageDTO wallImage) {
        WallImageEntity entity = mapper.toEntity(wallImage);
        return mapper.toDto(jpaRepository.save(entity));
    }

    @Override
    public void deleteById(Integer id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public void deleteByGymId(Integer gymId) {
        jpaRepository.deleteByGymId(gymId);
    }
}
