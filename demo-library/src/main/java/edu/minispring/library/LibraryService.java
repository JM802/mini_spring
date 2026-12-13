package edu.minispring.library;

import edu.minispring.core.Monitored;

public class LibraryService extends AbstractBorrowWorkflow implements LibraryOperations {
    private final BorrowEventPublisher publisher;

    public LibraryService(BookRepository repository, BorrowRecordStore records,
                          BorrowPolicyRouter router, BorrowEventPublisher publisher) {
        super(repository, records, router);
        this.publisher = publisher;
    }

    @Override
    @Monitored
    public BorrowRecord borrow(BorrowRequest request) {
        return executeBorrow(request);
    }

    @Override
    public void returnBook(String bookId) {
        findBook(bookId).giveBack();
    }

    @Override
    protected void afterBorrow(BorrowSucceededEvent event) {
        publisher.publish(event);
    }
}
