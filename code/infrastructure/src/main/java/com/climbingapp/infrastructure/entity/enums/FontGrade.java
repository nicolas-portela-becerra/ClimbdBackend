package com.climbingapp.infrastructure.entity.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** Fontainebleau boulder grades. Declaration order is the scale order, easiest first. */
public enum FontGrade {
    F3("3"),
    F4("4"),
    F4_PLUS("4+"),
    F5("5"),
    F5_PLUS("5+"),
    F6A("6A"),
    F6A_PLUS("6A+"),
    F6B("6B"),
    F6B_PLUS("6B+"),
    F6C("6C"),
    F6C_PLUS("6C+"),
    F7A("7A"),
    F7A_PLUS("7A+"),
    F7B("7B"),
    F7B_PLUS("7B+"),
    F7C("7C"),
    F7C_PLUS("7C+"),
    F8A("8A"),
    F8A_PLUS("8A+"),
    F8B("8B"),
    F8B_PLUS("8B+"),
    F8C("8C"),
    F8C_PLUS("8C+"),
    F9A("9A");

    private static final String VALID_LABELS =
            Arrays.stream(values()).map(FontGrade::getLabel).collect(Collectors.joining(", "));

    private final String label;

    FontGrade(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Reads a stored or typed label leniently: {@code " 6a+ "} is 6A+. Empty when off the scale.
     */
    public static Optional<FontGrade> fromLabel(String label) {
        if (label == null) {
            return Optional.empty();
        }
        String normalized = label.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(g -> g.label.equals(normalized)).findFirst();
    }

    /** The canonical label of a setter grade; rejects labels that aren't on the scale. */
    public static String canonical(String label) {
        return fromLabel(label)
                .map(FontGrade::getLabel)
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "Unknown grade '"
                                                + label
                                                + "'. Valid grades: "
                                                + VALID_LABELS
                                                + "."));
    }
}
