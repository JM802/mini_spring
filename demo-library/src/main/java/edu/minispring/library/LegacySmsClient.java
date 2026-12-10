package edu.minispring.library;

import java.util.ArrayList;
import java.util.List;

public final class LegacySmsClient {
    private final List<Delivery> deliveries = new ArrayList<>();

    public boolean pushText(String phone, String text) {
        deliveries.add(new Delivery(phone, text));
        return true;
    }

    public List<Delivery> getDeliveries() {
        return List.copyOf(deliveries);
    }
}
