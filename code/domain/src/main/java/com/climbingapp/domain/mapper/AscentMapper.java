package com.climbingapp.domain.mapper;

import com.climbingapp.domain.dto.AscentDTO;
import com.climbingapp.domain.dto.LogbookEntryDTO;
import com.climbingapp.infrastructure.entity.AscentEntity;
import com.climbingapp.infrastructure.entity.enums.FontGrade;
import com.climbingapp.infrastructure.view.LogbookEntryView;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AscentMapper {

    AscentDTO toDto(AscentEntity entity);

    @Mapping(target = "deleted", ignore = true)
    AscentEntity toEntity(AscentDTO dto);

    @Mapping(target = "grade", source = "boulderGrade")
    LogbookEntryDTO toLogbookEntry(LogbookEntryView view);

    List<LogbookEntryDTO> toLogbookEntries(List<LogbookEntryView> views);

    /** Stored setter grades are free text; labels off the scale become null (ungraded). */
    default FontGrade toGrade(String label) {
        return FontGrade.fromLabel(label).orElse(null);
    }
}
