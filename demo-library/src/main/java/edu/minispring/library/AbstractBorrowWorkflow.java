package edu.minispring.library;

public abstract class AbstractBorrowWorkflow {
    protected AbstractBorrowWorkflow(BookRepository repository, BorrowRecordStore records, BorrowPolicyRouter router) {}
    protected final BorrowRecord executeBorrow(BorrowRequest request) {
        throw new UnsupportedOperationException();
    }

    protected abstract void afterBorrow(BorrowSucceededEvent event);

}
