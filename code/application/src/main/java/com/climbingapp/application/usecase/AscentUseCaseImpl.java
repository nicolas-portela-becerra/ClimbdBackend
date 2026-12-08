package com.climbingapp.application.usecase;

import com.climbingapp.domain.dto.AscentDTO;
import com.climbingapp.domain.dto.BoulderDTO;
import com.climbingapp.domain.dto.GymDTO;
import com.climbingapp.domain.dto.LogbookEntryDTO;
import com.climbingapp.domain.exception.ConflictException;
import com.climbingapp.domain.exception.ForbiddenException;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.AscentRepository;
import com.climbingapp.domain.repository.BoulderRepository;
import com.climbingapp.domain.repository.GymRepository;
import com.climbingapp.domain.usecase.AscentUseCase;
import com.climbingapp.infrastructure.entity.enums.FontGrade;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
public class AscentUseCaseImpl implements AscentUseCase {

    /** Room for a phone clock that runs a little ahead of the server's. */
    static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(5);

    @Autowired private AscentRepository ascentRepository;

    @Autowired private BoulderRepository boulderRepository;

    @Autowired private GymRepository gymRepository;

    @Autowired private Clock clock;

    @Override
    @Transactional
    public LogbookEntryDTO logAscent(
            int boulderId, int userId, Instant climbedOn, Integer attempts) {
        BoulderDTO boulder = boulderRepository.findById(boulderId);

        if (boulder == null || boulder.getCompetitionId() != null) {
            throw new NotFoundException("Boulder " + boulderId + " does not exist.");
        }
        Instant now = Instant.now(clock);
        AscentDTO ascent = new AscentDTO();
        ascent.setUserId(userId);
        ascent.setBoulderId(boulderId);

        Instant moment = climbedOn != null ? climbedOn : now.truncatedTo(ChronoUnit.MICROS);
        ascent.setClimbedOn(validClimbedOn(moment, boulder, now));
        ascent.setAttempts(attempts);
        ascent.setCreatedDate(now);
        AscentDTO saved = ascentRepository.save(ascent);
        log.info("User {} logged ascent {} of boulder {}", userId, saved.getId(), boulderId);
        return toEntry(saved, boulder);
    }

    @Override
    @Transactional
    public LogbookEntryDTO updateAscent(
            int ascentId, int userId, Instant climbedOn, Integer attempts) {
        AscentDTO ascent = requireAscent(ascentId);

        if (!Objects.equals(ascent.getUserId(), userId)) {
            throw new ForbiddenException("You can only edit your own ascents.");
        }
        BoulderDTO boulder = boulderRepository.findById(ascent.getBoulderId());
        if (boulder == null) {
            throw new ConflictException(
                    "Boulder "
                            + ascent.getBoulderId()
                            + " was deleted. Its ascents can be removed but not edited.");
        }
        if (climbedOn == null) {
            throw new IllegalArgumentException("climbedOn is required.");
        }
        Instant now = Instant.now(clock);
        ascent.setClimbedOn(validClimbedOn(climbedOn, boulder, now));
        ascent.setAttempts(attempts);
        ascent.setUpdatedDate(now);
        return toEntry(ascentRepository.save(ascent), boulder);
    }

    @Override
    @Transactional
    public void deleteAscent(int ascentId) {
        requireAscent(ascentId);
        ascentRepository.deleteById(ascentId);
        log.info("Ascent {} deleted", ascentId);
    }

    @Override
    public List<LogbookEntryDTO> getLogbook(int userId) {
        // returns the user's whole logbook in one response; fine for a few thousand
        // ascents, page it if logbooks grow past that
        return ascentRepository.findLogbook(userId);
    }

    @Override
    public Page<LogbookEntryDTO> getFlashes(int userId, Pageable pageable) {
        return ascentRepository.findFlashes(userId, pageable);
    }

    private AscentDTO requireAscent(int ascentId) {
        AscentDTO ascent = ascentRepository.findById(ascentId);
        if (ascent == null) {
            throw new NotFoundException("Ascent " + ascentId + " does not exist.");
        }
        return ascent;
    }

    private static Instant validClimbedOn(Instant climbedOn, BoulderDTO boulder, Instant now) {
        if (climbedOn.isAfter(now.plus(FUTURE_TOLERANCE))) {
            throw new IllegalArgumentException("climbedOn can't be in the future.");
        }
        if (boulder.getCreatedDate() != null && climbedOn.isBefore(boulder.getCreatedDate())) {
            throw new IllegalArgumentException(
                    "climbedOn can't be before the boulder was created ("
                            + boulder.getCreatedDate()
                            + ").");
        }
        return climbedOn;
    }

    /** Builds the logbook row from data already loaded, so the client can add it to its list. */
    private LogbookEntryDTO toEntry(AscentDTO ascent, BoulderDTO boulder) {
        GymDTO gym = gymRepository.findById(boulder.getGymId());
        return new LogbookEntryDTO(
                ascent.getId(),
                boulder.getId(),
                ascent.getClimbedOn(),
                ascent.getAttempts(),
                boulder.getName(),
                FontGrade.fromLabel(boulder.getGrade()).orElse(null),
                boulder.getWallImageId(),
                false,
                boulder.getGymId(),
                gym != null ? gym.getName() : null);
    }
}
