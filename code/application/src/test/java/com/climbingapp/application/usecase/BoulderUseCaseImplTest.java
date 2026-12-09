package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.dto.BoulderDTO;
import com.climbingapp.domain.dto.HoldDTO;
import com.climbingapp.domain.exception.ConflictException;
import com.climbingapp.domain.repository.AscentRepository;
import com.climbingapp.domain.repository.BoulderRepository;
import com.climbingapp.domain.repository.GymStaffRepository;
import com.climbingapp.domain.repository.HoldRepository;
import com.climbingapp.domain.usecase.WallHoldUseCase;
import com.climbingapp.infrastructure.entity.enums.GymRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class BoulderUseCaseImplTest {

    private static final int GYM = 10;
    private static final int CREATOR = 5;
    private static final int SETTER = 7;

    @Mock private BoulderRepository boulderRepository;
    @Mock private HoldRepository holdRepository;
    @Mock private WallHoldUseCase wallHoldUseCase;
    @Mock private AscentRepository ascentRepository;
    @Mock private GymStaffRepository gymStaffRepository;

    private final BoulderUseCaseImpl useCase = new BoulderUseCaseImpl();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(useCase, "boulderRepository", boulderRepository);
        ReflectionTestUtils.setField(useCase, "holdRepository", holdRepository);
        ReflectionTestUtils.setField(useCase, "wallHoldUseCase", wallHoldUseCase);
        ReflectionTestUtils.setField(useCase, "ascentRepository", ascentRepository);
        ReflectionTestUtils.setField(useCase, "gymStaffRepository", gymStaffRepository);
        ReflectionTestUtils.setField(useCase, "clock", Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    private static BoulderDTO boulder(String name, String grade) {
        BoulderDTO boulder = new BoulderDTO();
        boulder.setId(1);
        boulder.setGymId(GYM);
        boulder.setCreatorId(CREATOR);
        boulder.setName(name);
        boulder.setGrade(grade);
        return boulder;
    }

    private static HoldDTO hold(BigDecimal x, BigDecimal y) {
        HoldDTO hold = new HoldDTO();
        hold.setCoordX(x);
        hold.setCoordY(y);
        hold.setRadiusRatio(new BigDecimal("0.0500"));
        hold.setColor(0);
        return hold;
    }

    /** What a float from the request becomes in {@code ApiDtoMapper.toBigDecimal}. */
    private static BigDecimal fromFloat(float value) {
        return BigDecimal.valueOf((double) value);
    }

    // ---- holds ------------------------------------------------------------------------

    @Test
    void updateBoulderPinsHoldsToTheUpdatedBoulder() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));

        // Attacker names a victim boulder (99) and an existing hold id in the body.
        HoldDTO injected1 = new HoldDTO();
        injected1.setId(500);
        injected1.setBoulderId(99);
        HoldDTO injected2 = new HoldDTO();
        injected2.setBoulderId(99);

        useCase.updateBoulder(boulder("b", "6A"), List.of(injected1, injected2), 1, true);

        verify(holdRepository).hardDeleteByBoulderId(1);
        verify(holdRepository).saveAll(List.of(injected1, injected2));
        for (HoldDTO hold : List.of(injected1, injected2)) {
            assertEquals(1, hold.getBoulderId());
            assertNull(hold.getId());
        }
    }

    @Test
    void updateBoulderReplacesHoldsEvenWhenCountAndDetailsAreUnchanged() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        HoldDTO moved = new HoldDTO();

        useCase.updateBoulder(boulder("b", "6A"), List.of(moved), 1, true);

        verify(holdRepository).hardDeleteByBoulderId(1);
        verify(holdRepository).saveAll(List.of(moved));
    }

    @Test
    void creatorCantMoveHoldsOnceSomeoneElseToppedTheBoulder() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(holdRepository.findByBoulderIdOrderBySequenceOrder(1))
                .thenReturn(List.of(hold(new BigDecimal("0.1235"), new BigDecimal("0.5000"))));
        when(ascentRepository.existsByBoulderIdAndUserIdNot(1, CREATOR)).thenReturn(true);
        List<HoldDTO> moved = List.of(hold(new BigDecimal("0.2000"), new BigDecimal("0.5000")));

        assertThrows(
                ConflictException.class,
                () -> useCase.updateBoulder(boulder("b", "6A"), moved, CREATOR, false));
        verify(holdRepository, never()).hardDeleteByBoulderId(1);
    }

    @Test
    void creatorCanMoveHoldsWhenOnlyTheyToppedIt() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(holdRepository.findByBoulderIdOrderBySequenceOrder(1))
                .thenReturn(List.of(hold(new BigDecimal("0.1235"), new BigDecimal("0.5000"))));
        when(ascentRepository.existsByBoulderIdAndUserIdNot(1, CREATOR)).thenReturn(false);
        List<HoldDTO> moved = List.of(hold(new BigDecimal("0.2000"), new BigDecimal("0.5000")));

        useCase.updateBoulder(boulder("b", "6A"), moved, CREATOR, false);

        verify(holdRepository).saveAll(moved);
    }

    @Test
    void creatorCanResendTheSameHoldsAfterAscentsDespiteFloatNoise() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(holdRepository.findByBoulderIdOrderBySequenceOrder(1))
                .thenReturn(List.of(hold(new BigDecimal("0.1235"), new BigDecimal("0.5000"))));
        // 0.1235f becomes 0.12349999696016312: same hold at the column's 4 decimals
        List<HoldDTO> same = List.of(hold(fromFloat(0.1235f), fromFloat(0.5f)));

        useCase.updateBoulder(boulder("b", "6A"), same, CREATOR, false);

        verify(holdRepository).saveAll(same);
        verify(ascentRepository, never()).existsByBoulderIdAndUserIdNot(any(), any());
    }

    @Test
    void staffCanMoveHoldsOfABoulderOthersTopped() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(gymStaffRepository.findRole(GYM, SETTER)).thenReturn(GymRole.SETTER);
        List<HoldDTO> moved = List.of(hold(new BigDecimal("0.2000"), new BigDecimal("0.5000")));

        useCase.updateBoulder(boulder("b", "6A"), moved, SETTER, false);

        verify(holdRepository).saveAll(moved);
        verify(ascentRepository, never()).existsByBoulderIdAndUserIdNot(any(), any());
    }

    @Test
    void adminCanMoveHoldsOfABoulderOthersTopped() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        List<HoldDTO> moved = List.of(hold(new BigDecimal("0.2000"), new BigDecimal("0.5000")));

        useCase.updateBoulder(boulder("b", "6A"), moved, 1, true);

        verify(holdRepository).saveAll(moved);
    }

    // ---- name and grade ---------------------------------------------------------------

    @Test
    void createBoulderStoresTheCanonicalGrade() {
        BoulderDTO request = boulder("b", " 6a+ ");
        when(boulderRepository.save(any(BoulderDTO.class))).thenAnswer(i -> i.getArgument(0));

        BoulderDTO saved = useCase.createBoulder(request, List.of());

        assertEquals("6A+", saved.getGrade());
    }

    @Test
    void createBoulderRejectsAGradeOffTheScale() {
        assertThrows(
                IllegalArgumentException.class,
                () -> useCase.createBoulder(boulder("b", "V5"), List.of()));
        verify(boulderRepository, never()).save(any());
    }

    @Test
    void updateBoulderCanonicalisesAChangedGrade() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(boulderRepository.save(any(BoulderDTO.class))).thenAnswer(i -> i.getArgument(0));

        BoulderDTO saved = useCase.updateBoulder(boulder("b", "7b"), List.of(), CREATOR, false);

        assertEquals("7B", saved.getGrade());
    }

    @Test
    void updateBoulderRejectsAChangedGradeOffTheScale() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));

        assertThrows(
                IllegalArgumentException.class,
                () -> useCase.updateBoulder(boulder("b", "V5"), List.of(), CREATOR, false));
    }

    @Test
    void updateBoulderKeepsAnUnchangedLegacyGrade() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "hard"));
        when(boulderRepository.save(any(BoulderDTO.class))).thenAnswer(i -> i.getArgument(0));
        BoulderDTO request = boulder("renamed", "hard");

        BoulderDTO saved = useCase.updateBoulder(request, List.of(), CREATOR, false);

        assertEquals("renamed", saved.getName());
        assertEquals("hard", saved.getGrade());
    }

    @Test
    void updateBoulderKeepsNameAndGradeWhenTheyAreMissing() {
        when(boulderRepository.findById(1)).thenReturn(boulder("b", "6A"));
        when(boulderRepository.save(any(BoulderDTO.class))).thenAnswer(i -> i.getArgument(0));
        BoulderDTO request = boulder(null, null);
        request.setDescription("new beta");

        useCase.updateBoulder(request, List.of(), CREATOR, false);

        ArgumentCaptor<BoulderDTO> saved = ArgumentCaptor.forClass(BoulderDTO.class);
        verify(boulderRepository).save(saved.capture());
        assertEquals("b", saved.getValue().getName());
        assertEquals("6A", saved.getValue().getGrade());
        assertEquals("new beta", saved.getValue().getDescription());
    }
}
