package edu.minispring.library;

public interface BookState {
    void requireBorrowable();
    void borrow(Book book);
    void giveBack(Book book);
    BookStatus status();

}
