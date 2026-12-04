package edu.minispring.core;

public class NoSuchBeanException extends MiniSpringException {
    public NoSuchBeanException(String message) {
        super(message);
    }

    public NoSuchBeanException(String message, Throwable cause) {
        super(message, cause);
    }

}
