package com.climbingapp.application.repository;

import com.climbingapp.domain.dto.AscentDTO;
import com.climbingapp.domain.dto.LogbookEntryDTO;
import com.climbingapp.domain.mapper.AscentMapper;
import com.climbingapp.domain.repository.AscentRepository;
import com.climbingapp.infrastructure.repository.AscentJPARepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AscentRepositoryImpl implements AscentRepository {

    @Autowired private AscentJPARepository jpaRepository;

    @Autowired private AscentMapper mapper;

    @Override
    public AscentDTO findById(Integer id) {
        return jpaRepository.findById(id).map(mapper::toDto).orElse(null);
    }

    @Override
    public AscentDTO save(AscentDTO ascent) {
        return mapper.toDto(jpaRepository.save(mapper.toEntity(ascent)));
    }

    @Override
    public void deleteById(Integer id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public boolean existsByBoulderIdAndUserIdNot(Integer boulderId, Integer userId) {
        return jpaRepository.existsByBoulderIdAndUserIdNot(boulderId, userId);
    }

    @Override
    public List<LogbookEntryDTO> findLogbook(Integer userId) {
        return mapper.toLogbookEntries(jpaRepository.findLogbook(userId));
    }

    @Override
    public Page<LogbookEntryDTO> findFlashes(Integer userId, Pageable pageable) {
        return jpaRepository.findFlashes(userId, pageable).map(mapper::toLogbookEntry);
    }
}
