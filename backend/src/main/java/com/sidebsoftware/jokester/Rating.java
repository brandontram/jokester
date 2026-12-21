package com.sidebsoftware.jokester;

/** What a user thought of a joke. */
public enum Rating {
    UP("up"),
    DOWN("down");

    static final String INVALID_RATING_MESSAGE = "Please provide a rating of up or down.";

    private final String value;

    Rating(String value) {
        this.value = value;
    }

    /** The rating as it appears in API requests and as a metric tag. */
    public String value() {
        return value;
    }

    /**
     * @param value "up" or "down"
     * @throws InvalidRatingException if the value is missing or anything else
     */
    public static Rating fromValue(String value) {
        for (Rating rating : values()) {
            if (rating.value.equals(value)) {
                return rating;
            }
        }
        throw new InvalidRatingException(INVALID_RATING_MESSAGE);
    }
}
