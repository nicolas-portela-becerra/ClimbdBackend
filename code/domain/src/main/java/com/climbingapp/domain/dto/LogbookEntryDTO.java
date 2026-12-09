package com.climbingapp.domain.dto;

import com.climbingapp.infrastructure.entity.enums.FontGrade;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** One ascent as the logbook screen shows it, with the boulder and gym it belongs to. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LogbookEntryDTO {

    private Integer id;

    private Integer boulderId;

    private Instant climbedOn;

    private Integer attempts;

    private String boulderName;

    private FontGrade grade;

    private Integer wallImageId;

    private boolean boulderDeleted;

    private Integer gymId;

    private String gymName;
}
