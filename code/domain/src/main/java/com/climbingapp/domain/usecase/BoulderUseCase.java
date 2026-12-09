package com.climbingapp.domain.usecase;

import com.climbingapp.domain.dto.BoulderDTO;
import com.climbingapp.domain.dto.BoulderResponseDTO;
import com.climbingapp.domain.dto.CompetitionBoulderDTO;
import com.climbingapp.domain.dto.HoldDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BoulderUseCase {

    String COMPETITION_BOULDERS_CACHE = "competitionBoulders";

    /** Boulders of a competition with their holds. Cached in Redis, no date checks. */
    List<CompetitionBoulderDTO> getCompetitionBoulders(int competitionId);

    BoulderDTO createBoulder(BoulderDTO boulderDTO, List<HoldDTO> holds);

    BoulderDTO getBoulderById(int id);

    List<HoldDTO> getBoulderHolds(int boulderId);

    Page<BoulderDTO> getAllBoulders(int gymId, Pageable pageable);

    Page<BoulderDTO> getAllNonCompBoulders(int gymId, Pageable pageable);

    Page<BoulderResponseDTO> getBouldersByWallImage(int wallImageId, Pageable pageable);

    /**
     * Updates name, grade, description and holds. A regular user (not admin, not staff) can't
     * change the holds once someone else has topped the boulder (409).
     */
    BoulderDTO updateBoulder(
            BoulderDTO boulderDTO, List<HoldDTO> holds, int actorId, boolean actorIsAdmin);

    void deleteBoulder(int id);
}
