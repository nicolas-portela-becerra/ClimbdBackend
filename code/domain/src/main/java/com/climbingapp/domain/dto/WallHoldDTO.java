package com.climbingapp.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WallHoldDTO {

    private Integer id;

    private Integer wallImageId;

    /** [[x, y], ...] as ratios of the photo width and height. */
    private List<List<Double>> polygon;

    /** MANUAL or DETECTED. */
    private String source;

    private Double confidence;

    private Integer createdBy;

    private Instant createdDate;

    private Instant updatedDate;
}
