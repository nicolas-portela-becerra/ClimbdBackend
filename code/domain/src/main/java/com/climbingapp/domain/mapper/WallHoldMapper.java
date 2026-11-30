package com.climbingapp.domain.mapper;

import com.climbingapp.domain.dto.WallHoldDTO;
import com.climbingapp.infrastructure.entity.WallHoldEntity;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface WallHoldMapper {

    WallHoldDTO toDto(WallHoldEntity entity);

    @Mapping(target = "deleted", ignore = true)
    WallHoldEntity toEntity(WallHoldDTO dto);

    List<WallHoldDTO> toDtoList(List<WallHoldEntity> entities);

    List<WallHoldEntity> toEntityList(List<WallHoldDTO> dtos);
}
