package edu.minispring.library;

public class LibraryService extends AbstractBorrowWorkflow implements LibraryOperations {
    public LibraryService(BookRepository repository, BorrowRecordStore records, BorrowPolicyRouter router, BorrowEventPublisher publisher) {
        super(repository, records, router);
    }

    @edu.minispring.core.Monitored
    public BorrowRecord borrow(BorrowRequest request) {
        throw new UnsupportedOperationException();
    }

    public void returnBook(String bookId) {
        throw new UnsupportedOperationException();
    }

    protected void afterBorrow(BorrowSucceededEvent event) {
        throw new UnsupportedOperationException();
    }

}
