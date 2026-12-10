package edu.minispring.library;

final class AvailableState implements BookState {
    @Override
    public void requireBorrowable() {
        // 可借状态无需拒绝
    }

    @Override
    public void borrow(Book book) {
        book.transitionTo(BookStatus.BORROWED);
    }

    @Override
    public void giveBack(Book book) {
        throw new BookStateException("图书当前为 AVAILABLE，无法归还");
    }

    @Override
    public BookStatus status() {
        return BookStatus.AVAILABLE;
    }
}
