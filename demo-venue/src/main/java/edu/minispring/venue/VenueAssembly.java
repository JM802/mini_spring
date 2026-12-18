package edu.minispring.venue;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;
import edu.minispring.core.ScopeType;

public final class VenueAssembly {
    private VenueAssembly() {
    }

    // 默认日志耗时实现
    public static MiniApplicationContext createContext() {
        return assemble(new MiniApplicationContext());
    }

    public static MiniApplicationContext createContext(TraceSink sink) {
        return assemble(new MiniApplicationContext(sink));
    }

    private static MiniApplicationContext assemble(MiniApplicationContext context) {
        try {
            context.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
            context.register("campusNotice", CampusNoticeSender.class, ScopeType.SINGLETON);
            context.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
            context.register("venueService", VenueService.class, ScopeType.SINGLETON);
            context.start();
            return context;
        } catch (Throwable failure) {
            try {
                context.close();
            } catch (Throwable closeFailure) {
                if (closeFailure != failure) {
                    failure.addSuppressed(closeFailure);
                }
            }
            throw failure;
        }
    }
}
