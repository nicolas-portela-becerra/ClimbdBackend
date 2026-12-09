package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.AscentEntity;
import com.climbingapp.infrastructure.view.LogbookEntryView;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AscentJPARepository extends JpaRepository<AscentEntity, Integer> {

    boolean existsByBoulderIdAndUserIdNot(Integer boulderId, Integer userId);

    /**
     * Every live ascent of the user, newest first. Native so it still sees deleted boulders and
     * gyms (their ascents stay in the logbook, flagged); the ascent filter is written by hand
     * because native SQL skips {@code @SQLRestriction}.
     */
    @Query(
            value =
                    """
                    SELECT a.id            AS id,
                           a.boulder_id    AS boulderId,
                           a.climbed_on    AS climbedOn,
                           a.attempts      AS attempts,
                           b."name"        AS boulderName,
                           b.grade         AS boulderGrade,
                           b.wall_image_id AS wallImageId,
                           b.is_deleted    AS boulderDeleted,
                           b.gym_id        AS gymId,
                           g."name"        AS gymName
                    FROM {h-schema}ascent a
                    JOIN {h-schema}boulder b ON b.id = a.boulder_id
                    JOIN {h-schema}gym g ON g.id = b.gym_id
                    WHERE a.user_id = :userId
                        AND a.is_deleted = false
                    ORDER BY a.climbed_on DESC, a.id DESC
                    """,
            nativeQuery = true)
    List<LogbookEntryView> findLogbook(@Param("userId") Integer userId);

    /**
     * The user's flashes (first ascent of a boulder in one attempt), newest first.
     * The countQuery is used to properly keep track of the elements and pages at the Pageable
     */
    @Query(
            value =
                    """
                    SELECT a.id            AS id,
                           a.boulder_id    AS boulderId,
                           a.climbed_on    AS climbedOn,
                           a.attempts      AS attempts,
                           b."name"        AS boulderName,
                           b.grade         AS boulderGrade,
                           b.wall_image_id AS wallImageId,
                           b.is_deleted    AS boulderDeleted,
                           b.gym_id        AS gymId,
                           g."name"        AS gymName
                    FROM (
                        SELECT a.*,
                               row_number() OVER (PARTITION BY a.boulder_id
                                                  ORDER BY a.climbed_on, a.id) = 1 AS first_ascent
                        FROM {h-schema}ascent a
                        WHERE a.user_id = :userId
                            AND a.is_deleted = false
                    ) a
                    JOIN {h-schema}boulder b ON b.id = a.boulder_id
                    JOIN {h-schema}gym g ON g.id = b.gym_id
                    WHERE a.first_ascent
                        AND a.attempts = 1
                    ORDER BY a.climbed_on DESC, a.id DESC
                    """,
            countQuery =
                    """
                    SELECT count(*)
                    FROM (
                        SELECT a.attempts,
                               row_number() OVER (PARTITION BY a.boulder_id
                                                  ORDER BY a.climbed_on, a.id) = 1 AS first_ascent
                        FROM {h-schema}ascent a
                        WHERE a.user_id = :userId
                            AND a.is_deleted = false
                    ) a
                    WHERE a.first_ascent
                        AND a.attempts = 1
                    """,
            nativeQuery = true)
    Page<LogbookEntryView> findFlashes(@Param("userId") Integer userId, Pageable pageable);
}
