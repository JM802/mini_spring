package edu.minispring.library;

public interface BorrowEventPublisher {
    void addListener(BorrowListener listener);
    void publish(BorrowSucceededEvent event);

}
