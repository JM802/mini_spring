package edu.minispring.library;

public class SynchronousBorrowEventPublisher implements BorrowEventPublisher {
    public void addListener(BorrowListener listener) {
        throw new UnsupportedOperationException();
    }

    public void publish(BorrowSucceededEvent event) {
        throw new UnsupportedOperationException();
    }

}
