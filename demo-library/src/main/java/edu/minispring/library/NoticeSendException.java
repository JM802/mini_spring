package edu.minispring.library;

public class NoticeSendException extends RuntimeException {
    public NoticeSendException(String message) {
        super(message);
    }

    public NoticeSendException(String message, Throwable cause) {
        super(message, cause);
    }

}
