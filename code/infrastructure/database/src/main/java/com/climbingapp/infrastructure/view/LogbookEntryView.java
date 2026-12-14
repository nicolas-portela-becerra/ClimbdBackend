package com.climbingapp.infrastructure.view;

import java.time.Instant;

/** One row of a user's logbook, read by the native logbook queries. */
public interface LogbookEntryView {
    Integer getId();

    Integer getBoulderId();

    Instant getClimbedOn();

    Short getAttempts();

    String getBoulderName();

    String getBoulderGrade();

    Integer getWallImageId();

    Boolean getBoulderDeleted();

    Integer getGymId();

    String getGymName();
}
