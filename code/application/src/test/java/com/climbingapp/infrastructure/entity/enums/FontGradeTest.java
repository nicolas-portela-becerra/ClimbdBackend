package com.climbingapp.infrastructure.entity.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

// Lives in the application module because infrastructure has no test setup.
class FontGradeTest {

    @Test
    void theScaleRunsFrom3To9AInOrder() {
        List<String> labels = Arrays.stream(FontGrade.values()).map(FontGrade::getLabel).toList();

        assertEquals(
                List.of(
                        "3", "4", "4+", "5", "5+", "6A", "6A+", "6B", "6B+", "6C", "6C+", "7A",
                        "7A+", "7B", "7B+", "7C", "7C+", "8A", "8A+", "8B", "8B+", "8C", "8C+",
                        "9A"),
                labels);
    }

    @Test
    void fromLabelIgnoresCaseAndSpaces() {
        assertEquals(Optional.of(FontGrade.F6A_PLUS), FontGrade.fromLabel(" 6a+ "));
        assertEquals(Optional.of(FontGrade.F4), FontGrade.fromLabel("4"));
    }

    @Test
    void labelsOffTheScaleAreEmpty() {
        assertTrue(FontGrade.fromLabel("V5").isEmpty());
        assertTrue(FontGrade.fromLabel("6A/6A+").isEmpty());
        assertTrue(FontGrade.fromLabel(null).isEmpty());
    }

    @Test
    void canonicalNormalisesOrRejects() {
        assertEquals("7B+", FontGrade.canonical("7b+"));
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> FontGrade.canonical("V5"));
        assertTrue(error.getMessage().startsWith("Unknown grade 'V5'. Valid grades: 3, 4, 4+"));
    }
}
