package com.sidebsoftware.jokester;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JokeController {

    private static final Logger log = LoggerFactory.getLogger(JokeController.class);
    static final String ERROR_MESSAGE = "Couldn't come up with a joke right now. Please try again.";
    static final int MAX_TOPIC_LENGTH = 100;
    static final String INVALID_TOPIC_MESSAGE = String.format("Please provide a topic of 1 to %d characters.", MAX_TOPIC_LENGTH);

    record JokeResponse(String joke) {
    }

    record RatingRequest(String rating) {
    }

    record ErrorResponse(String error) {
    }

    private final JokeService jokeService;
    private final JokeRatingService jokeRatingService;

    public JokeController(JokeService jokeService, JokeRatingService jokeRatingService) {
        this.jokeService = jokeService;
        this.jokeRatingService = jokeRatingService;
    }

    @GetMapping("/api/joke")
    public JokeResponse joke(@RequestParam(defaultValue = "") String topic) {
        String trimmedTopic = topic.strip();
        if (trimmedTopic.isEmpty() || trimmedTopic.length() > MAX_TOPIC_LENGTH) {
            throw new InvalidTopicException(INVALID_TOPIC_MESSAGE);
        }
        return new JokeResponse(jokeService.tellJoke(trimmedTopic));
    }

    @PostMapping("/api/joke/rating")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rate(@RequestBody RatingRequest request) {
        jokeRatingService.rate(Rating.fromValue(request.rating()));
    }

    @ExceptionHandler(InvalidTopicException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidTopic(InvalidTopicException e) {
        return new ErrorResponse(e.getMessage());
    }

    @ExceptionHandler(InvalidRatingException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidRating(InvalidRatingException e) {
        return new ErrorResponse(e.getMessage());
    }

    @ExceptionHandler(JokeGenerationException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ErrorResponse handleGenerationFailure(JokeGenerationException e) {
        log.warn("Joke generation failed", e);
        return new ErrorResponse(ERROR_MESSAGE);
    }
}
