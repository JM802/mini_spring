package edu.minispring.library;

public final class Book {
    private final String id;
    private BookState state;

    public Book(String id, BookStatus status) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        if (status == null) {
            throw new IllegalArgumentException("status 不能为 null");
        }
        this.id = id;
        this.state = stateOf(status);
    }

    public String getId() {
        return id;
    }

    public BookStatus getStatus() {
        return state.status();
    }

    public void requireBorrowable() {
        state.requireBorrowable();
    }

    public void borrow() {
        state.borrow(this);
    }

    public void giveBack() {
        state.giveBack(this);
    }

    // 仅供状态对象切换状态，业务调用方只使用 public 行为方法
    void transitionTo(BookStatus next) {
        this.state = stateOf(next);
    }

    private static BookState stateOf(BookStatus status) {
        return switch (status) {
            case AVAILABLE -> new AvailableState();
            case BORROWED -> new BorrowedState();
            case MAINTENANCE -> new MaintenanceState();
        };
    }
}
