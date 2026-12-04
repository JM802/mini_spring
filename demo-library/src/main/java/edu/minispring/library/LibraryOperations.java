package edu.minispring.library;

public interface LibraryOperations {
    BorrowRecord borrow(BorrowRequest request);
    void returnBook(String bookId);

}
