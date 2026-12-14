package com.amigoscode.orderapi.order;

import java.util.Map;

/** A 400 whose ProblemDetail carries an {@code errors} object keyed by field/parameter name. */
public class InvalidInputException extends RuntimeException {

    private final Map<String, String> errors;

    public InvalidInputException(Map<String, String> errors) {
        super("Invalid input: " + errors);
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> errors() {
        return errors;
    }
}
