package com.climbingapp.domain.mapper;

import com.climbingapp.domain.dto.CompetitionResultDTO;
import com.climbingapp.infrastructure.entity.CompetitionResultEntity;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CompetitionResultMapper {

    CompetitionResultDTO toDto(CompetitionResultEntity entity);

    @Mapping(target = "deleted", ignore = true)
    CompetitionResultEntity toEntity(CompetitionResultDTO dto);

    List<CompetitionResultDTO> toDtoList(List<CompetitionResultEntity> entities);

    List<CompetitionResultEntity> toEntityList(List<CompetitionResultDTO> dtos);
}
