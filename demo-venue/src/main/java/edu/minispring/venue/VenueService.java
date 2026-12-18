package edu.minispring.venue;

import edu.minispring.core.Component;
import edu.minispring.core.Monitored;
import edu.minispring.core.Qualifier;

/**
 * Venue reservation service storing records and sending synchronous confirmation notices.
 */
@Component
public class VenueService implements VenueOperations {
    private final VenueStore store;
    private final NoticeSender sender;

    public VenueService(VenueStore store, @Qualifier("emailNotice") NoticeSender sender) {
        if (store == null) {
            throw new IllegalArgumentException("VenueStore must not be null");
        }
        if (sender == null) {
            throw new IllegalArgumentException("NoticeSender must not be null");
        }
        this.store = store;
        this.sender = sender;
    }

    @Override
    @Monitored
    public String reserve(String activityId, String room, String leader) {
        if (activityId == null || activityId.isBlank()) {
            throw new IllegalArgumentException("Activity ID must not be null or blank");
        }
        if (room == null || room.isBlank()) {
            throw new IllegalArgumentException("Room must not be null or blank");
        }
        if (leader == null || leader.isBlank()) {
            throw new IllegalArgumentException("Leader must not be null or blank");
        }
        String record = activityId + ":" + room;
        store.save(record);
        String receipt = "场地已登记:" + record;
        sender.send(leader, receipt);
        return receipt;
    }

    @Override
    public int getRegisteredCount() {
        return store.findAll().size();
    }
}
