package com.sidebsoftware.jokester;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
        service.rate(Rating.UP);
        assertCounts(1, 0);
    }

    @Test
    void countsThumbsDown() {
        service.rate(Rating.DOWN);
        assertCounts(0, 1);
    }

    private void assertCounts(double up, double down) {
        assertThat(count("up")).isEqualTo(up);
        assertThat(count("down")).isEqualTo(down);
    }

    private double count(String rating) {
        return meters.get("jokester.joke.ratings").tag("rating", rating).counter().count();
    }
}
