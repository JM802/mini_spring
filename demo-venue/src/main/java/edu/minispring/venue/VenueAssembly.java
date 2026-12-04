package edu.minispring.venue;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;

public final class VenueAssembly {
    private VenueAssembly() {}
    public static MiniApplicationContext createContext() {
        throw new UnsupportedOperationException();
    }

    public static MiniApplicationContext createContext(TraceSink sink) {
        throw new UnsupportedOperationException();
    }

}
