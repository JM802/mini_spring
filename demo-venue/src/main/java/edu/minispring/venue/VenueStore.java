package edu.minispring.venue;

import edu.minispring.core.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * In-memory store preserving venue reservation records in insertion order.
 */
@Component
public class VenueStore {
    private final List<String> records = new ArrayList<>();

    public VenueStore() {}

    public void save(String record) {
        if (record == null || record.isBlank()) {
            throw new IllegalArgumentException("Venue record must not be null or blank");
        }
        records.add(record);
    }

    public List<String> findAll() {
        return List.copyOf(records);
    }
}
