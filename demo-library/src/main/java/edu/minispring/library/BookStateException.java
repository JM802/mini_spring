package edu.minispring.library;

public class BookStateException extends RuntimeException {
    public BookStateException(String message) {
        super(message);
    }

    public BookStateException(String message, Throwable cause) {
        super(message, cause);
    }

}
