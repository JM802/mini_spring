package edu.minispring.library;

import java.util.ArrayList;
import java.util.List;

public class AuditListener implements BorrowListener {
    private final List<BorrowSucceededEvent> events = new ArrayList<>();

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        events.add(event);
    }

    public List<BorrowSucceededEvent> getEvents() {
        return List.copyOf(events);
    }
}
