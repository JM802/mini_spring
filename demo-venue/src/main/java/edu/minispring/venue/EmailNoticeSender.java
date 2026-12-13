package edu.minispring.venue;

import java.util.ArrayList;
import java.util.List;

/**
 * Simulated email notice sender recording deliveries in send order.
 */
public class EmailNoticeSender implements NoticeSender {
    private final List<Delivery> deliveries = new ArrayList<>();

    public EmailNoticeSender() {}

    @Override
    public void send(String recipient, String message) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("Recipient must not be null or blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message must not be null or blank");
        }
        deliveries.add(new Delivery(recipient, message));
    }

    public List<Delivery> getDeliveries() {
        return List.copyOf(deliveries);
    }
}
