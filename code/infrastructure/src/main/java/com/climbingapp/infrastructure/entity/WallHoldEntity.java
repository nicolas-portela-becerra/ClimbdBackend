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

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "wall_hold")
@Getter
@Setter
@NoArgsConstructor
public class WallHoldEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "wall_image_id", nullable = false)
    private Integer wallImageId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "polygon", nullable = false)
    private List<List<Double>> polygon;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "confidence")
    private Float confidence;

    @Column(name = "created_by", nullable = false)
    private Integer createdBy;

    @Column(name = "created_date", nullable = false)
    private Instant createdDate;

    @Column(name = "updated_date")
    private Instant updatedDate;
}
