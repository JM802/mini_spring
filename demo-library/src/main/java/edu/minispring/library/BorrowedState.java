package edu.minispring.library;

final class BorrowedState implements BookState {
    @Override
    public void requireBorrowable() {
        throw new BookStateException("图书当前为 BORROWED，不可借阅");
    }

    @Override
    public void borrow(Book book) {
        throw new BookStateException("图书当前为 BORROWED，不可重复借阅");
    }

    @Override
    public void giveBack(Book book) {
        book.transitionTo(BookStatus.AVAILABLE);
    }

    @Override
    public BookStatus status() {
        return BookStatus.BORROWED;
    }
}
