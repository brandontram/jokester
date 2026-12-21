package com.sidebsoftware.jokester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RatingTest {

    @Test
    void parsesKnownValues() {
        assertThat(Rating.fromValue("up")).isEqualTo(Rating.UP);
        assertThat(Rating.fromValue("down")).isEqualTo(Rating.DOWN);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"UP", "sideways"})
    void rejectsAnythingElse(String value) {
        assertThrows(InvalidRatingException.class, () -> Rating.fromValue(value));
    }
}
