package com.climbingapp.infrastructure.entity;

import com.climbingapp.infrastructure.entity.enums.CompetitionType;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "competition", uniqueConstraints = @UniqueConstraint(columnNames = {"id", "gym_id"}))
@Getter
@Setter
@NoArgsConstructor
@SQLDelete(sql = "UPDATE {h-schema}competition SET is_deleted = true WHERE id = ?")
@SQLRestriction("is_deleted = false")
public class CompetitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "gym_id", nullable = false)
    private Integer gymId;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "type", nullable = false, columnDefinition = "comp_type")
    private CompetitionType type;

    @Column(name = "grace_minutes", nullable = false)
    private Integer graceMinutes;

    @Column(name = "base_points")
    private Integer basePoints;

    @Column(name = "attempt_penalty")
    private Integer attemptPenalty;

    @Column(name = "min_points")
    private Integer minPoints;

    @Column(name = "date_from", nullable = false)
    private Instant dateFrom;

    @Column(name = "date_to", nullable = false)
    private Instant dateTo;

    @Column(name = "created_date", nullable = false)
    private Instant createdDate;

    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted;
}
