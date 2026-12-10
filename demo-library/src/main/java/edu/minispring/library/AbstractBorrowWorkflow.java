package edu.minispring.library;

public abstract class AbstractBorrowWorkflow {
    private final BookRepository repository;
    private final BorrowRecordStore records;
    private final BorrowPolicyRouter router;

    protected AbstractBorrowWorkflow(BookRepository repository, BorrowRecordStore records, BorrowPolicyRouter router) {
        this.repository = repository;
        this.records = records;
        this.router = router;
    }

    protected final BorrowRecord executeBorrow(BorrowRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Borrow request is required");
        }
        String readerId = request.readerId();
        if (readerId == null || readerId.isBlank()) {
            throw new IllegalArgumentException("Reader ID is required");
        }
        ReaderType readerType = request.readerType();
        if (readerType == null) {
            throw new IllegalArgumentException("Reader type is required");
        }

        String bookId = request.bookId();
        Book book = findBook(bookId);
        book.requireBorrowable();
        int loanDays = router.route(readerType).loanDays();
        book.borrow();

        BorrowRecord record = new BorrowRecord(readerId, bookId, loanDays);
        records.save(record);
        afterBorrow(new BorrowSucceededEvent(request, record));
        return record;
    }

    protected final Book findBook(String bookId) {
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("Book ID is required");
        }
        return repository.findById(bookId);
    }

    protected abstract void afterBorrow(BorrowSucceededEvent event);

}
