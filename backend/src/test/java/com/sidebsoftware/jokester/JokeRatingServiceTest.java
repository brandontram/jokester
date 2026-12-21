package com.sidebsoftware.jokester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JokeRatingServiceTest {

    private SimpleMeterRegistry meters;
    private JokeRatingService service;

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        service = new JokeRatingService(meters);
    }

    @Test
    void bothCountersStartAtZero() {
        assertCounts(0, 0);
    }

    @Test
    void countsThumbsUp() {
        service.rate("up");
        assertCounts(1, 0);
    }

    @Test
    void countsThumbsDown() {
        service.rate("down");
        assertCounts(0, 1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"UP", "sideways"})
    void invalidRatingThrowsAndCountsNothing(String rating) {
        assertThrows(InvalidRatingException.class, () -> service.rate(rating));
        assertCounts(0, 0);
        assertThat(meters.getMeters()).hasSize(2);
    }

    private void assertCounts(double up, double down) {
        assertThat(count("up")).isEqualTo(up);
        assertThat(count("down")).isEqualTo(down);
    }

    private double count(String rating) {
        return meters.get("jokester.joke.ratings").tag("rating", rating).counter().count();
    }
}
