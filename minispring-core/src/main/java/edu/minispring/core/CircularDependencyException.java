package edu.minispring.core;

public class CircularDependencyException extends MiniSpringException {
    public CircularDependencyException(String message) {
        super(message);
    }

    public CircularDependencyException(String message, Throwable cause) {
        super(message, cause);
    }

}
