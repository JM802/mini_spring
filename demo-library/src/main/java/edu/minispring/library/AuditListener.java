package edu.minispring.library;

public class AuditListener implements BorrowListener {
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        throw new UnsupportedOperationException();
    }

    public java.util.List<BorrowSucceededEvent> getEvents() {
        throw new UnsupportedOperationException();
    }

}
