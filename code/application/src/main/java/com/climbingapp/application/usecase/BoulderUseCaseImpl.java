package com.climbingapp.application.usecase;

import com.climbingapp.domain.dto.BoulderDTO;
import com.climbingapp.domain.dto.BoulderResponseDTO;
import com.climbingapp.domain.dto.CompetitionBoulderDTO;
import com.climbingapp.domain.dto.HoldDTO;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.exception.ConflictException;
import com.climbingapp.domain.mapper.BoulderMapper;
import com.climbingapp.domain.repository.AscentRepository;
import com.climbingapp.domain.repository.BoulderRepository;
import com.climbingapp.domain.repository.GymStaffRepository;
import com.climbingapp.domain.repository.HoldRepository;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.domain.usecase.BoulderUseCase;
import com.climbingapp.domain.usecase.WallHoldUseCase;
import com.climbingapp.infrastructure.entity.enums.FontGrade;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BoulderUseCaseImpl implements BoulderUseCase {

    @Autowired private BoulderRepository boulderRepository;

    @Autowired private HoldRepository holdRepository;

    @Autowired private WallHoldUseCase wallHoldUseCase;

    @Autowired private UserRepository userRepository;

    @Autowired private AscentRepository ascentRepository;

    @Autowired private GymStaffRepository gymStaffRepository;

    @Autowired private BoulderMapper boulderMapper;

    @Autowired private Clock clock;

    @Override
    @Transactional
    public BoulderDTO createBoulder(BoulderDTO boulderDTO, List<HoldDTO> holds) {
        try {
            wallHoldUseCase.requireHoldsInWall(holds, boulderDTO.getWallImageId());
            boulderDTO.setGrade(FontGrade.canonical(boulderDTO.getGrade()));
            Instant now = Instant.now(clock);
            boulderDTO.setCreatedDate(now);
            BoulderDTO savedBoulder = boulderRepository.save(boulderDTO);
            log.info("Boulder created: {}", savedBoulder);
            holds.forEach(
                    hold -> {
                        hold.setBoulderId(savedBoulder.getId());
                        hold.setCreatedDate(now);
                    });
            holdRepository.saveAll(holds);
            log.info(
                    "{} holds created for boulder with id: {}", holds.size(), savedBoulder.getId());
            return savedBoulder;
        } catch (Exception e) {
            log.info("Boulder could not be saved: {}", e.getMessage());
            throw e;
        }
    }

    @Override
    public BoulderDTO getBoulderById(int id) {
        try {
            return boulderRepository.findById(id);
        } catch (Exception e) {
            log.error("Error finding boulder by id: {}", e.getMessage());
            throw e;
        }
    }

    @Override
    public List<HoldDTO> getBoulderHolds(int boulderId) {
        return holdRepository.findByBoulderIdOrderBySequenceOrder(boulderId);
    }

    @Override
    @Cacheable(cacheNames = COMPETITION_BOULDERS_CACHE, key = "#competitionId", sync = true)
    public List<CompetitionBoulderDTO> getCompetitionBoulders(int competitionId) {
        return boulderRepository.findByCompetitionId(competitionId).stream()
                .map(
                        boulder ->
                                new CompetitionBoulderDTO(
                                        boulder,
                                        holdRepository.findByBoulderIdOrderBySequenceOrder(
                                                boulder.getId())))
                .toList();
    }

    @Override
    public Page<BoulderDTO> getAllBoulders(int gymId, Pageable pageable) {
        try {
            return boulderRepository.findByGymId(gymId, pageable);
        } catch (Exception e) {
            log.error("Error retrieving boulders for gym with id {}: {}", gymId, e.getMessage());
            throw e;
        }
    }

    @Override
    public Page<BoulderDTO> getAllNonCompBoulders(int gymId, Pageable pageable) {
        try {
            return boulderRepository.findByGymIdWithoutCompetition(gymId, pageable);
        } catch (Exception e) {
            log.error(
                    "Error retrieving non comp boulders for gym with id {}: {}",
                    gymId,
                    e.getMessage());
            throw e;
        }
    }

    @Override
    public Page<BoulderResponseDTO> getBouldersByWallImage(int wallImageId, Pageable pageable) {
        try {
            Page<BoulderDTO> page =
                    boulderRepository.findByWallImageIdWithoutCompetition(wallImageId, pageable);
            List<BoulderResponseDTO> boulderResponseDTOList = addCreatorToBoulder(page);
            return new PageImpl<>(boulderResponseDTOList, pageable, page.getTotalElements());
        } catch (Exception e) {
            log.error(
                    "Error retrieving boulders for wall image with id {}: {}",
                    wallImageId,
                    e.getMessage());
            throw e;
        }
    }

    @Override
    @Transactional
    public BoulderDTO updateBoulder(
            BoulderDTO boulderDTO, List<HoldDTO> holds, int actorId, boolean actorIsAdmin) {
        try {
            BoulderDTO currentBoulder = boulderRepository.findById(boulderDTO.getId());
            BoulderDTO updatedBoulder = currentBoulder;
            wallHoldUseCase.requireHoldsInWall(holds, currentBoulder.getWallImageId());
            requireHoldsUnlocked(currentBoulder, holds, actorId, actorIsAdmin);

            if (!ObjectUtils.nullSafeEquals(currentBoulder, boulderDTO)) {
                updatedBoulder = updateBoulderDto(boulderDTO, currentBoulder);
                log.debug("Boulder {} updated", currentBoulder.getId());
            }
            updateHoldsDto(currentBoulder.getId(), holds);
            return updatedBoulder;
        } catch (Exception e) {
            log.error("Error updating boulder: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * A regular user can't change the holds of their boulder once someone else has topped it: those
     * logbook entries would describe a problem nobody climbed. Staff and admins are exempt. Only
     * the creator, staff and admins reach here ({@code canEditBoulder}), so "not admin and not
     * staff" is the creator as a regular user.
     */
    private void requireHoldsUnlocked(
            BoulderDTO boulder, List<HoldDTO> holds, int actorId, boolean actorIsAdmin) {
        if (holds == null
                || holds.isEmpty()
                || actorIsAdmin
                || gymStaffRepository.findRole(boulder.getGymId(), actorId) != null
                || sameHolds(
                        holdRepository.findByBoulderIdOrderBySequenceOrder(boulder.getId()), holds)
                || !ascentRepository.existsByBoulderIdAndUserIdNot(
                        boulder.getId(), boulder.getCreatorId())) {
            return;
        }
        throw new ConflictException(
                "Boulder "
                        + boulder.getId()
                        + " has been topped by other climbers, its holds can't change."
                        + " Create a new boulder instead.");
    }

    /**
     * Clients send every hold on each edit, so compare positions instead of rejecting any edit.
     * Requests carry floats and columns are NUMERIC(5,4), hence the scale. wallHoldId is ignored:
     * linking a circle to the mapped hold under it doesn't change the problem.
     */
    static boolean sameHolds(List<HoldDTO> current, List<HoldDTO> requested) {
        return holdCounts(current).equals(holdCounts(requested));
    }

    private static Map<String, Long> holdCounts(List<HoldDTO> holds) {
        return holds.stream()
                .collect(
                        Collectors.groupingBy(
                                hold ->
                                        scaled(hold.getCoordX())
                                                + "|"
                                                + scaled(hold.getCoordY())
                                                + "|"
                                                + scaled(hold.getRadiusRatio())
                                                + "|"
                                                + hold.getColor(),
                                Collectors.counting()));
    }

    private static String scaled(BigDecimal value) {
        return value == null ? null : value.setScale(4, RoundingMode.HALF_UP).toPlainString();
    }

    private void updateHoldsDto(int boulderId, List<HoldDTO> holds) {
        if (holds != null && !holds.isEmpty()) {
            Instant now = Instant.now(clock);
            holds.forEach(
                    hold -> {
                        hold.setId(null);
                        hold.setBoulderId(boulderId);
                        hold.setCreatedDate(now);
                        hold.setUpdatedDate(now);
                    });
            holdRepository.hardDeleteByBoulderId(boulderId);
            holdRepository.saveAll(holds);
        }
    }

    private BoulderDTO updateBoulderDto(BoulderDTO newBoulder, BoulderDTO currentBoulder) {
        if (newBoulder.getName() != null) {
            currentBoulder.setName(newBoulder.getName());
        }
        currentBoulder.setDescription(newBoulder.getDescription());

        if (newBoulder.getGrade() != null
                && !Objects.equals(newBoulder.getGrade(), currentBoulder.getGrade())) {
            currentBoulder.setGrade(FontGrade.canonical(newBoulder.getGrade()));
        }
        currentBoulder.setUpdatedDate(Instant.now(clock));
        return boulderRepository.save(currentBoulder);
    }

    @Override
    @Transactional
    public void deleteBoulder(int id) {
        try {
            holdRepository.deleteByBoulderId(id);
            boulderRepository.deleteById(id);
            log.info("Boulder with id {} deleted successfully", id);
        } catch (Exception e) {
            log.error("Error deleting boulder with id {}: {}", id, e.getMessage());
            throw e;
        }
    }

    private List<BoulderResponseDTO> addCreatorToBoulder(Page<BoulderDTO> boulders) {
        Map<Integer, UserDTO> creators =
                userRepository
                        .findAllById(
                                boulders.getContent().stream()
                                        .map(BoulderDTO::getCreatorId)
                                        .collect(Collectors.toSet()))
                        .stream()
                        .collect(Collectors.toMap(UserDTO::getId, Function.identity()));
        return boulders.getContent().stream()
                .map(
                        boulder ->
                                boulderMapper.toResponseDTO(
                                        boulder, creators.get(boulder.getCreatorId())))
                .toList();
    }
}
