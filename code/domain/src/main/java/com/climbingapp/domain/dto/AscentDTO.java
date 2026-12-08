package com.climbingapp.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AscentDTO {

    private Integer id;

    private Integer userId;

    private Integer boulderId;

    /** When the boulder was topped. Several ascents of the same boulder can share a day. */
    private Instant climbedOn;

    /** 1–999, or null when not counted. */
    private Integer attempts;

    private Instant createdDate;

    private Instant updatedDate;
}
