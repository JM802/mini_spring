package edu.minispring.venue;

import edu.minispring.core.MiniApplicationContext;

public final class VenueDemo {
    private VenueDemo() {}
    public static void main(String[] args) {
        try (MiniApplicationContext context = VenueAssembly.createContext()) {
            VenueOperations service = context.getBean(VenueOperations.class);
            System.out.println(service.reserve("A-801", "教学楼 201", "小林"));
            System.out.println(service.getRegisteredCount());
        }
    }

}
