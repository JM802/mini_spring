package edu.minispring.core;

public class BeanDestructionException extends MiniSpringException {
    public BeanDestructionException(String message) {
        super(message);
    }

    public BeanDestructionException(String message, Throwable cause) {
        super(message, cause);
    }

}
