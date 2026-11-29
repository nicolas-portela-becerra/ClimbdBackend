package com.climbingapp.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HoldDTO {

    private Integer id;

    private Integer boulderId;

    private BigDecimal coordX;

    private BigDecimal coordY;

    private BigDecimal radiusRatio;

    private Integer color;

    private Integer wallHoldId;

    private Instant createdDate;

    private Instant updatedDate;
}
