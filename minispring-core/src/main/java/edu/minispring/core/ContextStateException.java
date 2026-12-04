package edu.minispring.core;

public class ContextStateException extends MiniSpringException {
    public ContextStateException(String message) {
        super(message);
    }

    public ContextStateException(String message, Throwable cause) {
        super(message, cause);
    }

}
