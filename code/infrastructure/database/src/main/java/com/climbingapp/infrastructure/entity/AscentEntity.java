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

import java.time.Instant;

@Entity
@Table(name = "ascent")
@Getter
@Setter
@NoArgsConstructor
@SQLDelete(sql = "UPDATE {h-schema}ascent SET is_deleted = true WHERE id = ?")
@SQLRestriction("is_deleted = false")
public class AscentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "boulder_id", nullable = false)
    private Integer boulderId;

    @Column(name = "climbed_on", nullable = false)
    private Instant climbedOn;

    @Column(name = "attempts")
    private Short attempts;

    @Column(name = "created_date", nullable = false)
    private Instant createdDate;

    @Column(name = "updated_date")
    private Instant updatedDate;

    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted;
}
