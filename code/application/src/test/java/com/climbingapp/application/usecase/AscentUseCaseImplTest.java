package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.climbingapp.infrastructure.entity.enums.FontGrade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

@ExtendWith(MockitoExtension.class)
class AscentUseCaseImplTest {

    private static final Instant NOW = Instant.parse("2026-12-08T18:00:00Z");
    private static final Instant BOULDER_CREATED = Instant.parse("2026-10-01T10:00:00Z");
    private static final int USER = 5;
    private static final int OTHER_USER = 6;

    @Mock private AscentRepository ascentRepository;
    @Mock private BoulderRepository boulderRepository;
    @Mock private GymRepository gymRepository;

    private final AscentUseCaseImpl useCase = new AscentUseCaseImpl();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(useCase, "ascentRepository", ascentRepository);
        ReflectionTestUtils.setField(useCase, "boulderRepository", boulderRepository);
        ReflectionTestUtils.setField(useCase, "gymRepository", gymRepository);
        ReflectionTestUtils.setField(useCase, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static BoulderDTO boulder() {
        BoulderDTO boulder = new BoulderDTO();
        boulder.setId(42);
        boulder.setGymId(3);
        boulder.setWallImageId(11);
        boulder.setName("Crimp Shrimp");
        boulder.setGrade("6b+");
        boulder.setCreatedDate(BOULDER_CREATED);
        return boulder;
    }

    private static AscentDTO ascent(int ownerId) {
        AscentDTO ascent = new AscentDTO();
        ascent.setId(981);
        ascent.setUserId(ownerId);
        ascent.setBoulderId(42);
        ascent.setClimbedOn(NOW.minus(Duration.ofDays(1)));
        ascent.setAttempts(3);
        return ascent;
    }

    private void gymIsKnown() {
        GymDTO gym = new GymDTO();
        gym.setName("TestGYM");
        when(gymRepository.findById(3)).thenReturn(gym);
    }

    private void saveReturnsItsArgumentWithAnId() {
        when(ascentRepository.save(any(AscentDTO.class)))
                .thenAnswer(
                        invocation -> {
                            AscentDTO saved = invocation.getArgument(0);
                            if (saved.getId() == null) {
                                saved.setId(981);
                            }
                            return saved;
                        });
    }

    // ---- log --------------------------------------------------------------------------

    @Test
    void logAscentReturnsTheRowTheLogbookListShows() {
        when(boulderRepository.findById(42)).thenReturn(boulder());
        gymIsKnown();
        saveReturnsItsArgumentWithAnId();

        LogbookEntryDTO entry = useCase.logAscent(42, USER, null, 1);

        assertEquals(981, entry.getId());
        assertEquals(42, entry.getBoulderId());
        assertEquals(NOW, entry.getClimbedOn());
        assertEquals(1, entry.getAttempts());
        assertEquals("Crimp Shrimp", entry.getBoulderName());
        assertEquals(FontGrade.F6B_PLUS, entry.getGrade());
        assertEquals(11, entry.getWallImageId());
        assertEquals(3, entry.getGymId());
        assertEquals("TestGYM", entry.getGymName());
        assertFalse(entry.isBoulderDeleted());

        ArgumentCaptor<AscentDTO> saved = ArgumentCaptor.forClass(AscentDTO.class);
        verify(ascentRepository).save(saved.capture());
        assertEquals(USER, saved.getValue().getUserId());
        assertEquals(NOW, saved.getValue().getCreatedDate());
    }

    @Test
    void logAscentOfAMissingOrDeletedBoulderIsNotFound() {
        assertThrows(NotFoundException.class, () -> useCase.logAscent(42, USER, null, null));
        verify(ascentRepository, never()).save(any());
    }

    @Test
    void competitionBouldersCantBeLogged() {
        BoulderDTO boulder = boulder();
        boulder.setCompetitionId(9);
        when(boulderRepository.findById(42)).thenReturn(boulder);

        assertThrows(NotFoundException.class, () -> useCase.logAscent(42, USER, null, null));
    }

    @Test
    void climbedOnSlightlyAheadOfTheServerClockIsAccepted() {
        when(boulderRepository.findById(42)).thenReturn(boulder());
        gymIsKnown();
        saveReturnsItsArgumentWithAnId();
        Instant phoneClock = NOW.plus(AscentUseCaseImpl.FUTURE_TOLERANCE);

        assertEquals(phoneClock, useCase.logAscent(42, USER, phoneClock, null).getClimbedOn());
    }

    @Test
    void climbedOnInTheFutureIsRejected() {
        when(boulderRepository.findById(42)).thenReturn(boulder());
        Instant tomorrow = NOW.plus(Duration.ofDays(1));

        assertThrows(
                IllegalArgumentException.class, () -> useCase.logAscent(42, USER, tomorrow, null));
    }

    @Test
    void climbedOnBeforeTheBoulderExistedIsRejected() {
        when(boulderRepository.findById(42)).thenReturn(boulder());
        Instant before = BOULDER_CREATED.minusSeconds(1);

        assertThrows(
                IllegalArgumentException.class, () -> useCase.logAscent(42, USER, before, null));
    }

    @Test
    void legacyGradeOffTheScaleComesBackUngraded() {
        BoulderDTO boulder = boulder();
        boulder.setGrade("hard");
        when(boulderRepository.findById(42)).thenReturn(boulder);
        gymIsKnown();
        saveReturnsItsArgumentWithAnId();

        assertEquals(null, useCase.logAscent(42, USER, null, null).getGrade());
    }

    // ---- update -----------------------------------------------------------------------

    @Test
    void updateAscentReplacesMomentAndAttempts() {
        when(ascentRepository.findById(981)).thenReturn(ascent(USER));
        when(boulderRepository.findById(42)).thenReturn(boulder());
        gymIsKnown();
        saveReturnsItsArgumentWithAnId();
        Instant earlier = NOW.minus(Duration.ofDays(3));

        LogbookEntryDTO entry = useCase.updateAscent(981, USER, earlier, null);

        assertEquals(earlier, entry.getClimbedOn());
        assertEquals(null, entry.getAttempts());
        ArgumentCaptor<AscentDTO> saved = ArgumentCaptor.forClass(AscentDTO.class);
        verify(ascentRepository).save(saved.capture());
        assertEquals(NOW, saved.getValue().getUpdatedDate());
    }

    @Test
    void onlyTheOwnerEditsAnAscent() {
        when(ascentRepository.findById(981)).thenReturn(ascent(OTHER_USER));

        assertThrows(ForbiddenException.class, () -> useCase.updateAscent(981, USER, NOW, null));
        verify(ascentRepository, never()).save(any());
    }

    @Test
    void ascentsOfADeletedBoulderAreReadOnly() {
        when(ascentRepository.findById(981)).thenReturn(ascent(USER));

        assertThrows(ConflictException.class, () -> useCase.updateAscent(981, USER, NOW, null));
    }

    @Test
    void updateAscentNeedsClimbedOn() {
        when(ascentRepository.findById(981)).thenReturn(ascent(USER));
        when(boulderRepository.findById(42)).thenReturn(boulder());

        assertThrows(
                IllegalArgumentException.class, () -> useCase.updateAscent(981, USER, null, 2));
    }

    @Test
    void updateOfAMissingAscentIsNotFound() {
        assertThrows(NotFoundException.class, () -> useCase.updateAscent(981, USER, NOW, null));
    }

    // ---- delete -----------------------------------------------------------------------

    @Test
    void deleteAscentSoftDeletesIt() {
        when(ascentRepository.findById(981)).thenReturn(ascent(USER));

        useCase.deleteAscent(981);

        verify(ascentRepository).deleteById(981);
    }

    @Test
    void deleteOfAMissingAscentIsNotFound() {
        assertThrows(NotFoundException.class, () -> useCase.deleteAscent(981));
        verify(ascentRepository, never()).deleteById(any());
    }
}
