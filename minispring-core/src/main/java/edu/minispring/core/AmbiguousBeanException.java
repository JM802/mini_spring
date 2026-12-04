package edu.minispring.core;

public class AmbiguousBeanException extends MiniSpringException {
    public AmbiguousBeanException(String message) {
        super(message);
    }

    public AmbiguousBeanException(String message, Throwable cause) {
        super(message, cause);
    }

}
