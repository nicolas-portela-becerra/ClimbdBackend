package com.climbingapp.domain.repository;

import com.climbingapp.domain.dto.AscentDTO;
import com.climbingapp.domain.dto.LogbookEntryDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AscentRepository {

    AscentDTO findById(Integer id);

    AscentDTO save(AscentDTO ascent);

    void deleteById(Integer id);

    /** Whether anyone other than {@code userId} has topped the boulder. */
    boolean existsByBoulderIdAndUserIdNot(Integer boulderId, Integer userId);

    /** Every live ascent of the user, in every gym, newest first. */
    List<LogbookEntryDTO> findLogbook(Integer userId);

    /** The user's flashes, newest first. */
    Page<LogbookEntryDTO> findFlashes(Integer userId, Pageable pageable);
}
