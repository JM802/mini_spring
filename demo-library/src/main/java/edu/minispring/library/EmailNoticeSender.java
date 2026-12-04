package edu.minispring.library;

import java.util.ArrayList;
import java.util.List;

public class EmailNoticeSender implements NoticeSender {
    private final List<Delivery> deliveries = new ArrayList<>();

    @Override
    public void send(String recipient, String message) {
        deliveries.add(new Delivery(recipient, message));
    }

    public List<Delivery> getDeliveries() {
        return List.copyOf(deliveries);
    }
}
