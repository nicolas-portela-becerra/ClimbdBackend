package com.climbingapp.domain.mapper;

import com.climbingapp.domain.dto.GymStaffDTO;
import com.climbingapp.infrastructure.entity.GymStaffEntity;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface GymStaffMapper {

    GymStaffDTO toDto(GymStaffEntity entity);

    @Mapping(target = "deleted", ignore = true)
    GymStaffEntity toEntity(GymStaffDTO dto);

    List<GymStaffDTO> toDtoList(List<GymStaffEntity> entities);

    List<GymStaffEntity> toEntityList(List<GymStaffDTO> dtos);
}
