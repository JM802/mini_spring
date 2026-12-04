package edu.minispring.venue;

import edu.minispring.core.Monitored;
import edu.minispring.core.Qualifier;

public class VenueService implements VenueOperations {
    public VenueService(VenueStore store, @Qualifier("emailNotice") NoticeSender sender) {}
    @Monitored
    public String reserve(String activityId, String room, String leader) {
        throw new UnsupportedOperationException();
    }

    public int getRegisteredCount() {
        throw new UnsupportedOperationException();
    }

}
