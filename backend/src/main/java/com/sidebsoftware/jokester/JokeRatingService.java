package com.sidebsoftware.jokester;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

/** Counts how many jokes users liked and disliked. The counts exist only as a metric. */
@Service
public class JokeRatingService {

    static final String INVALID_RATING_MESSAGE = "Please provide a rating of up or down.";

    private static final String METRIC_NAME = "jokester.joke.ratings";
    private static final String RATING_KEY = "rating";
    private static final String UP = "up";
    private static final String DOWN = "down";

    private final Counter up;
    private final Counter down;

    public JokeRatingService(MeterRegistry meterRegistry) {
        // Registered up front so both ratings report 0 before the first click.
        this.up = counter(meterRegistry, UP);
        this.down = counter(meterRegistry, DOWN);
    }

    /**
     * @param rating "up" or "down"
     * @throws InvalidRatingException if the rating is missing or anything else
     */
    public void rate(String rating) {
        switch (rating) {
            case UP -> up.increment();
            case DOWN -> down.increment();
            case null, default -> throw new InvalidRatingException(INVALID_RATING_MESSAGE);
        }
    }

    private static Counter counter(MeterRegistry meterRegistry, String rating) {
        return Counter.builder(METRIC_NAME)
                .description("Joke ratings given by users")
                .tag(RATING_KEY, rating)
                .register(meterRegistry);
    }
}
