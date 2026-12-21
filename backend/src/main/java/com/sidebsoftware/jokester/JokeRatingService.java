package com.sidebsoftware.jokester;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Counts how many jokes users liked and disliked. The counts exist only as a metric. */
@Service
public class JokeRatingService {

    private static final String METRIC_NAME = "jokester.joke.ratings";
    private static final String RATING_KEY = "rating";

    private final Map<Rating, Counter> counters = new EnumMap<>(Rating.class);

    public JokeRatingService(MeterRegistry meterRegistry) {
        // Registered up front so every rating reports 0 before the first click.
        for (Rating rating : Rating.values()) {
            counters.put(rating, Counter.builder(METRIC_NAME)
                    .description("Joke ratings given by users")
                    .tag(RATING_KEY, rating.value())
                    .register(meterRegistry));
        }
    }

    public void rate(Rating rating) {
        counters.get(rating).increment();
    }
}
