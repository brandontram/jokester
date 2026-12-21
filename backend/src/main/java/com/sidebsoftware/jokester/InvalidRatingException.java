package com.sidebsoftware.jokester;

/** Thrown when a joke rating is missing or is not one of the accepted values. */
public class InvalidRatingException extends RuntimeException {

    public InvalidRatingException(String message) {
        super(message);
    }
}
