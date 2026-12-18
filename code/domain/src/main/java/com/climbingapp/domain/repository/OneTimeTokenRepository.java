package com.climbingapp.domain.repository;

import java.time.Duration;

public interface OneTimeTokenRepository {

    enum Purpose {
        ACTIVATE_ACCOUNT(Duration.ofHours(24)),
        RESET_PASSWORD(Duration.ofMinutes(30));

        public final Duration ttl;

        Purpose(Duration ttl) {
            this.ttl = ttl;
        }
    }

    /** The raw token, or null while the cooldown for this user and purpose is running. */
    String issue(int userId, Purpose purpose);

    /** The user id, once. Null if the token is unknown, expired, used or for another purpose. */
    Integer consume(String token, Purpose purpose);
}
