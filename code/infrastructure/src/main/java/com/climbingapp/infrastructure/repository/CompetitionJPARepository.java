package com.climbingapp.infrastructure.repository;

import com.climbingapp.infrastructure.entity.CompetitionEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface CompetitionJPARepository extends JpaRepository<CompetitionEntity, Integer> {

    Page<CompetitionEntity> findByGymId(Integer gymId, Pageable pageable);

    boolean existsByIdAndGymId(Integer id, Integer gymId);

    @Query(
            """
        SELECT c FROM CompetitionEntity c
        WHERE c.gymId = :gymId
        AND c.dateTo > :threshold
        ORDER BY c.dateFrom ASC
    """)
    List<CompetitionEntity> findByGymIdAndDateToAfterOrderByDateFromAsc(
            Integer gymId, Instant threshold);

    @Query(
            value =
                    """
        SELECT c.id FROM {h-schema}competition c
        WHERE c.is_deleted = false
            AND c.date_to + make_interval(mins => c.grace_minutes) < :now
    """,
            nativeQuery = true)
    List<Integer> findClosedIds(@Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CompetitionEntity c set c.isDeleted = true where c.id in :ids")
    void deleteByIdIn(@Param("ids") Collection<Integer> ids);

    @Query("select c.id from CompetitionEntity c where c.gymId = :gymId")
    List<Integer> findIdsByGymId(@Param("gymId") Integer gymId);
}
