package com.climbingapp.application.usecase;

import com.climbingapp.domain.dto.HoldDTO;
import com.climbingapp.domain.dto.UserDTO;
import com.climbingapp.domain.dto.WallHoldDTO;
import com.climbingapp.domain.dto.WallHoldMapDTO;
import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.exception.ConflictException;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.HoldRepository;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.domain.repository.WallHoldRepository;
import com.climbingapp.domain.repository.WallImageRepository;
import com.climbingapp.domain.usecase.WallHoldUseCase;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WallHoldUseCaseImpl implements WallHoldUseCase {

    static final int MAX_HOLDS = 1000;
    static final int MIN_POINTS = 3;
    static final int MAX_POINTS = 64;

    @Autowired private WallHoldRepository wallHoldRepository;

    @Autowired private HoldRepository holdRepository;

    @Autowired private WallImageRepository wallImageRepository;

    @Autowired private UserRepository userRepository;

    @Autowired private Clock clock;

    // The editor renews the lock every 30 s, so an abandoned editor frees the wall within this.
    static final Duration LOCK_TTL = Duration.ofMinutes(2);

    @Override
    @Transactional(readOnly = true)
    public WallHoldMapDTO getMap(Integer wallImageId) {
        WallImageDTO wall = findWall(wallImageId);
        boolean locked =
                wall.getHoldsLockedBy() != null
                        && wall.getHoldsLockExpires() != null
                        && wall.getHoldsLockExpires().isAfter(Instant.now(clock));
        return toMap(
                wall,
                locked ? owner(wall.getHoldsLockedBy()) : null,
                wallHoldRepository.findByWallImageId(wallImageId));
    }

    @Override
    @Transactional
    public Instant lock(Integer wallImageId, Integer gymId, Integer userId) {
        findWallInGym(wallImageId, gymId);
        return takeLock(wallImageId, userId);
    }

    @Override
    @Transactional
    public void unlock(Integer wallImageId, Integer gymId, Integer userId) {
        findWallInGym(wallImageId, gymId);
        wallImageRepository.releaseHoldsLock(wallImageId, userId);
    }

    @Override
    @Transactional
    public WallHoldMapDTO saveMap(
            Integer wallImageId,
            Integer gymId,
            List<WallHoldDTO> holds,
            Integer userId,
            boolean release) {
        WallImageDTO wall = findWallInGym(wallImageId, gymId);
        // Also renews the lock; the row stays locked until commit, so no one can take it mid-save.
        takeLock(wallImageId, userId);
        if (holds.size() > MAX_HOLDS) {
            throw new IllegalArgumentException("A wall can have at most " + MAX_HOLDS + " holds");
        }
        holds.forEach(WallHoldUseCaseImpl::validate);

        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        Map<Integer, WallHoldDTO> existing =
                wallHoldRepository.findByWallImageId(wallImageId).stream()
                        .collect(Collectors.toMap(WallHoldDTO::getId, Function.identity()));
        Set<Integer> kept = new HashSet<>();
        List<WallHoldDTO> toSave =
                holds.stream()
                        .map(
                                h -> {
                                    if (h.getId() == null) {
                                        h.setWallImageId(wallImageId);
                                        h.setCreatedBy(userId);
                                        h.setCreatedDate(now);
                                        return h;
                                    }
                                    WallHoldDTO current = existing.get(h.getId());
                                    if (current == null || !kept.add(h.getId())) {
                                        throw new IllegalArgumentException(
                                                "Invalid hold id " + h.getId());
                                    }
                                    current.setPolygon(h.getPolygon());
                                    current.setSource(h.getSource());
                                    current.setConfidence(h.getConfidence());
                                    current.setUpdatedDate(now);
                                    return current;
                                })
                        .toList();
        List<Integer> removed =
                existing.keySet().stream().filter(id -> !kept.contains(id)).toList();
        if (!removed.isEmpty()) {
            holdRepository.clearWallHoldIds(removed);
            wallHoldRepository.deleteAllById(removed);
        }
        List<WallHoldDTO> saved = wallHoldRepository.saveAll(toSave);

        wallImageRepository.updateHoldsUpdatedDate(wallImageId, now);
        if (release) wallImageRepository.releaseHoldsLock(wallImageId, userId);
        wall.setHoldsUpdatedDate(now);
        return toMap(wall, release ? null : owner(userId), saved);
    }

    private Instant takeLock(Integer wallImageId, Integer userId) {
        Instant now = Instant.now(clock);
        Instant expires = now.plus(LOCK_TTL);
        if (!wallImageRepository.acquireHoldsLock(wallImageId, userId, now, expires)) {
            throw new ConflictException("Someone else is mapping this wall.");
        }
        return expires;
    }

    private WallHoldMapDTO.LockOwner owner(Integer userId) {
        UserDTO user = userRepository.findById(userId);
        return new WallHoldMapDTO.LockOwner(userId, user == null ? "" : user.getName());
    }

    @Override
    public void requireHoldsInWall(List<HoldDTO> holds, Integer wallImageId) {
        Set<Integer> ids =
                holds.stream()
                        .map(HoldDTO::getWallHoldId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        if (!ids.isEmpty()
                && wallHoldRepository.countByIdInAndWallImageId(ids, wallImageId) != ids.size()) {
            throw new IllegalArgumentException("wallHoldId does not belong to the boulder's wall");
        }
    }

    private WallImageDTO findWall(Integer id) {
        WallImageDTO wall = wallImageRepository.findSummaryById(id);
        if (wall == null) {
            throw new NotFoundException("Wall image with id " + id + " does not exist.");
        }
        return wall;
    }

    private WallImageDTO findWallInGym(Integer id, Integer gymId) {
        WallImageDTO wall = findWall(id);
        if (!Objects.equals(wall.getGymId(), gymId)) {
            throw new NotFoundException("Wall image with id " + id + " does not exist.");
        }
        return wall;
    }

    private WallHoldMapDTO toMap(
            WallImageDTO wall, WallHoldMapDTO.LockOwner lockedBy, List<WallHoldDTO> holds) {
        Instant version = wall.getHoldsUpdatedDate();
        String status =
                version == null
                        ? "NONE"
                        : version.isBefore(wall.getUploadedDate()) ? "STALE" : "READY";
        return new WallHoldMapDTO(wall.getId(), status, version, lockedBy, holds);
    }

    /** Trust boundary: 3..64 finite points inside 0..1, non-zero area, valid source/confidence. */
    static void validate(WallHoldDTO hold) {
        List<List<Double>> poly = hold.getPolygon();
        if (poly == null || poly.size() < MIN_POINTS || poly.size() > MAX_POINTS) {
            throw new IllegalArgumentException(
                    "An outline needs " + MIN_POINTS + " to " + MAX_POINTS + " points");
        }
        double area = 0;
        for (int i = 0; i < poly.size(); i++) {
            List<Double> p = poly.get(i);
            List<Double> q = poly.get((i + 1) % poly.size());
            if (invalidPoint(p) || invalidPoint(q)) {
                throw new IllegalArgumentException("Outline points must be [x, y] within 0..1");
            }
            area += p.get(0) * q.get(1) - q.get(0) * p.get(1);
        }
        if (Math.abs(area) < 1e-9) {
            throw new IllegalArgumentException("An outline must have a non-zero area");
        }
        if (!"MANUAL".equals(hold.getSource()) && !"DETECTED".equals(hold.getSource())) {
            throw new IllegalArgumentException("Invalid source " + hold.getSource());
        }
        Double c = hold.getConfidence();
        if (c != null && !(c >= 0 && c <= 1)) {
            throw new IllegalArgumentException("Confidence must be between 0 and 1");
        }
    }

    private static boolean invalidPoint(List<Double> p) {
        return p == null
                || p.size() != 2
                || !p.stream().allMatch(v -> v != null && v >= 0 && v <= 1); // NaN fails >=
    }
}
