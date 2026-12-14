package com.amigoscode.lb;

/** Thrown by {@code get()} / selection when no instance address is registered. Unchecked. */
public final class NoInstancesException extends RuntimeException {

    public NoInstancesException() {
        super("no instances registered");
    }

    public NoInstancesException(String message) {
        super(message);
    }
}
