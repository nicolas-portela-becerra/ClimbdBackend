package com.climbingapp.domain.usecase;

import com.climbingapp.domain.dto.LogbookEntryDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

public interface AscentUseCase {

    /** Logs a top of a live, non-competition boulder. A null {@code climbedOn} means now. */
    LogbookEntryDTO logAscent(int boulderId, int userId, Instant climbedOn, Integer attempts);

    /** Replaces the moment and attempts of the user's own ascent. */
    LogbookEntryDTO updateAscent(int ascentId, int userId, Instant climbedOn, Integer attempts);

    /** Authorised by {@code @gymSecurity.canDeleteAscent}. */
    void deleteAscent(int ascentId);

    /** Every live ascent of the user, in every gym, newest first. */
    List<LogbookEntryDTO> getLogbook(int userId);

    Page<LogbookEntryDTO> getFlashes(int userId, Pageable pageable);
}
