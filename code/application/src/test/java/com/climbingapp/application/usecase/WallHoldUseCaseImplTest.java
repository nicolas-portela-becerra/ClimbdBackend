package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

class WallHoldUseCaseImplTest {

    static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");
    static final List<List<Double>> TRIANGLE =
            List.of(List.of(0.1, 0.1), List.of(0.5, 0.1), List.of(0.3, 0.5));

    WallHoldRepository holds = mock(WallHoldRepository.class);
    HoldRepository boulderHolds = mock(HoldRepository.class);
    WallImageRepository walls = mock(WallImageRepository.class);
    UserRepository users = mock(UserRepository.class);
    WallHoldUseCaseImpl useCase = new WallHoldUseCaseImpl();
    WallImageDTO wall = new WallImageDTO();

    @BeforeEach
    void setUp() {
        wall.setId(1);
        wall.setGymId(3);
        wall.setUploadedDate(Instant.parse("2026-11-01T00:00:00Z"));
        when(walls.findSummaryById(1)).thenReturn(wall);
        when(holds.saveAll(any())).thenAnswer(WallHoldUseCaseImplTest::echo);
        // User 7 can take the lock; user 8 finds it held.
        when(walls.acquireHoldsLock(1, 7, NOW, NOW.plus(WallHoldUseCaseImpl.LOCK_TTL)))
                .thenReturn(true);
        UserDTO user = new UserDTO();
        user.setName("Ana");
        when(users.findById(7)).thenReturn(user);
        ReflectionTestUtils.setField(useCase, "userRepository", users);
        ReflectionTestUtils.setField(useCase, "wallHoldRepository", holds);
        ReflectionTestUtils.setField(useCase, "holdRepository", boulderHolds);
        ReflectionTestUtils.setField(useCase, "wallImageRepository", walls);
        ReflectionTestUtils.setField(useCase, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static Object echo(InvocationOnMock i) {
        return new ArrayList<>(i.<List<WallHoldDTO>>getArgument(0));
    }

    static WallHoldDTO hold(Integer id, List<List<Double>> polygon) {
        WallHoldDTO h = new WallHoldDTO();
        h.setId(id);
        h.setPolygon(polygon);
        h.setSource("MANUAL");
        return h;
    }

    @Test
    void saveKeepsIdsDeletesMissingAndMarksMapReady() {
        when(holds.findByWallImageId(1))
                .thenReturn(List.of(hold(10, TRIANGLE), hold(11, TRIANGLE)));

        WallHoldMapDTO map =
                useCase.saveMap(1, 3, List.of(hold(10, TRIANGLE), hold(null, TRIANGLE)), 7, false);

        // Boulder holds on the removed hold fall back to their circle, as ON DELETE SET NULL did.
        InOrder order = inOrder(boulderHolds, holds);
        order.verify(boulderHolds).clearWallHoldIds(List.of(11));
        order.verify(holds).deleteAllById(List.of(11));
        verify(walls).updateHoldsUpdatedDate(1, NOW);
        assertEquals("READY", map.status());
        assertEquals(NOW, map.version());
        assertEquals(
                java.util.Arrays.asList(10, null),
                map.holds().stream().map(WallHoldDTO::getId).toList());
    }

    @Test
    void saveWithoutRemovedHoldsDeletesNothing() {
        when(holds.findByWallImageId(1)).thenReturn(List.of(hold(10, TRIANGLE)));

        useCase.saveMap(1, 3, List.of(hold(10, TRIANGLE)), 7, false);

        verify(boulderHolds, never()).clearWallHoldIds(any());
        verify(holds, never()).deleteAllById(any());
    }

    @Test
    void saveRejectsIdFromAnotherWall() {
        when(holds.findByWallImageId(1)).thenReturn(List.of());
        assertThrows(
                IllegalArgumentException.class,
                () -> useCase.saveMap(1, 3, List.of(hold(99, TRIANGLE)), 7, false));
    }

    @Test
    void saveRejectsWallOfAnotherGym() {
        assertThrows(NotFoundException.class, () -> useCase.saveMap(1, 4, List.of(), 7, false));
    }

    @Test
    void saveNeedsTheLockAndKeepsItUnlessReleased() {
        assertThrows(ConflictException.class, () -> useCase.saveMap(1, 3, List.of(), 8, false));
        verify(holds, never()).saveAll(any());

        assertEquals(
                new WallHoldMapDTO.LockOwner(7, "Ana"),
                useCase.saveMap(1, 3, List.of(), 7, false).lockedBy());
        verify(walls, never()).releaseHoldsLock(1, 7);

        assertNull(useCase.saveMap(1, 3, List.of(), 7, true).lockedBy());
        verify(walls).releaseHoldsLock(1, 7);
    }

    @Test
    void lockIsRefusedWhileSomeoneElseHoldsIt() {
        assertEquals(NOW.plus(WallHoldUseCaseImpl.LOCK_TTL), useCase.lock(1, 3, 7));
        assertThrows(ConflictException.class, () -> useCase.lock(1, 3, 8));
        assertThrows(NotFoundException.class, () -> useCase.lock(1, 4, 7));
    }

    @Test
    void mapShowsWhoIsEditingOnlyWhileTheLockIsLive() {
        when(holds.findByWallImageId(1)).thenReturn(List.of());
        wall.setHoldsLockedBy(7);
        wall.setHoldsLockExpires(NOW.plusSeconds(30));
        assertEquals(new WallHoldMapDTO.LockOwner(7, "Ana"), useCase.getMap(1).lockedBy());
        wall.setHoldsLockExpires(NOW.minusSeconds(1));
        assertNull(useCase.getMap(1).lockedBy());
    }

    @Test
    void saveRejectsBadPolygons() {
        List<List<Double>> flat = List.of(List.of(0.1, 0.1), List.of(0.2, 0.2), List.of(0.3, 0.3));
        List<List<Double>> outside =
                List.of(List.of(0.1, 0.1), List.of(1.5, 0.1), List.of(0.3, 0.5));
        List<List<Double>> twoPoints = List.of(List.of(0.1, 0.1), List.of(0.5, 0.1));
        for (List<List<Double>> bad : List.of(flat, outside, twoPoints)) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> useCase.saveMap(1, 3, List.of(hold(null, bad)), 7, false));
        }
    }

    @Test
    void statusIsNoneReadyOrStale() {
        when(holds.findByWallImageId(1)).thenReturn(List.of());
        assertEquals("NONE", useCase.getMap(1).status());
        wall.setHoldsUpdatedDate(Instant.parse("2026-12-01T00:00:00Z"));
        assertEquals("READY", useCase.getMap(1).status());
        wall.setHoldsUpdatedDate(Instant.parse("2026-10-01T00:00:00Z"));
        assertEquals("STALE", useCase.getMap(1).status());
    }

    @Test
    void wallHoldIdsMustBelongToTheWall() {
        com.climbingapp.domain.dto.HoldDTO linked = new com.climbingapp.domain.dto.HoldDTO();
        linked.setWallHoldId(5);
        when(holds.countByIdInAndWallImageId(java.util.Set.of(5), 1)).thenReturn(0L);
        assertThrows(
                IllegalArgumentException.class,
                () -> useCase.requireHoldsInWall(List.of(linked), 1));
        when(holds.countByIdInAndWallImageId(java.util.Set.of(5), 1)).thenReturn(1L);
        useCase.requireHoldsInWall(List.of(linked), 1);
    }
}
