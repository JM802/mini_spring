package edu.minispring.core;

public class DuplicateBeanException extends MiniSpringException {
    public DuplicateBeanException(String message) {
        super(message);
    }

    public DuplicateBeanException(String message, Throwable cause) {
        super(message, cause);
    }

}
