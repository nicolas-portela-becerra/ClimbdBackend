package com.climbingapp.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "\"hold\"")
@Getter
@Setter
@NoArgsConstructor
@SQLDelete(sql = "UPDATE {h-schema}\"hold\" SET is_deleted = true WHERE id = ?")
@SQLRestriction("is_deleted = false")
public class HoldEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "boulder_id", nullable = false)
    private Integer boulderId;

    @Column(name = "coord_x", nullable = false, precision = 5, scale = 4)
    private BigDecimal coordX;

    @Column(name = "coord_y", nullable = false, precision = 5, scale = 4)
    private BigDecimal coordY;

    @Column(name = "radius_ratio", nullable = false, precision = 5, scale = 4)
    private BigDecimal radiusRatio;

    @Column(name = "color")
    private Integer color;

    @Column(name = "wall_hold_id")
    private Integer wallHoldId;

    @Column(name = "created_date", nullable = false)
    private Instant createdDate;

    @Column(name = "updated_date")
    private Instant updatedDate;

    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted;
}
