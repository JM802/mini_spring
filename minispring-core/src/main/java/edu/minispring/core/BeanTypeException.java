package edu.minispring.core;

public class BeanTypeException extends MiniSpringException {
    public BeanTypeException(String message) {
        super(message);
    }

    public BeanTypeException(String message, Throwable cause) {
        super(message, cause);
    }

}
