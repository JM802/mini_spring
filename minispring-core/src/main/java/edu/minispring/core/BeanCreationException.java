package edu.minispring.core;

public class BeanCreationException extends MiniSpringException {
    public BeanCreationException(String message) {
        super(message);
    }

    public BeanCreationException(String message, Throwable cause) {
        super(message, cause);
    }

}
