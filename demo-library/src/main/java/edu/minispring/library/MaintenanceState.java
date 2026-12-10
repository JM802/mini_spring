package edu.minispring.library;

final class MaintenanceState implements BookState {
    @Override
    public void requireBorrowable() {
        throw new BookStateException("图书当前为 MAINTENANCE，不可借阅");
    }

    @Override
    public void borrow(Book book) {
        throw new BookStateException("图书当前为 MAINTENANCE，不可借阅");
    }

    @Override
    public void giveBack(Book book) {
        throw new BookStateException("图书当前为 MAINTENANCE，不可归还");
    }

    @Override
    public BookStatus status() {
        return BookStatus.MAINTENANCE;
    }
}
