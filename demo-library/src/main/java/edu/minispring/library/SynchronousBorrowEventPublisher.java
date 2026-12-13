package edu.minispring.library;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class SynchronousBorrowEventPublisher implements BorrowEventPublisher {
    private final List<BorrowListener> listeners = new ArrayList<>();

    @Override
    public void addListener(BorrowListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    @Override
    public void publish(BorrowSucceededEvent event) {
        for (BorrowListener listener : List.copyOf(listeners)) {
            listener.onBorrowSucceeded(event);
        }
    }
}
