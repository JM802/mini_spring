package edu.minispring.library;

public final class Book {
    public Book(String id, BookStatus status) {}
    public String getId() {
        throw new UnsupportedOperationException();
    }

    public BookStatus getStatus() {
        throw new UnsupportedOperationException();
    }

    public void requireBorrowable() {
        throw new UnsupportedOperationException();
    }

    public void borrow() {
        throw new UnsupportedOperationException();
    }

    public void giveBack() {
        throw new UnsupportedOperationException();
    }
    void transitionTo(BookStatus next) {
        throw new UnsupportedOperationException();
    }

}
