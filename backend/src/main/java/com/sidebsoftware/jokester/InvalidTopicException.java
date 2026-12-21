package com.sidebsoftware.jokester;

/** Thrown when the requested joke topic is missing, blank, or too long. */
public class InvalidTopicException extends RuntimeException {

    public InvalidTopicException(String message) {
        super(message);
    }
}
