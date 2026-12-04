package edu.minispring.library;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;

import static edu.minispring.core.ScopeType.SINGLETON;

public final class LibraryAssembly {
    private LibraryAssembly() {}

    public static MiniApplicationContext createContext(NoticeChannel channel) {
        return configure(new MiniApplicationContext(), channel);
    }

    public static MiniApplicationContext createContext(NoticeChannel channel, TraceSink sink) {
        return configure(new MiniApplicationContext(sink), channel);
    }

    private static MiniApplicationContext configure(MiniApplicationContext context, NoticeChannel channel) {
        try {
            if (channel == null) {
                throw new IllegalArgumentException("Notice channel is required");
            }

            context.register("bookRepository", InMemoryBookRepository.class, SINGLETON);
            context.register("borrowRecordStore", InMemoryBorrowRecordStore.class, SINGLETON);
            context.register("studentPolicy", StudentPolicy.class, SINGLETON);
            context.register("teacherPolicy", TeacherPolicy.class, SINGLETON);
            context.register("borrowPolicyRouter", DefaultBorrowPolicyRouter.class, SINGLETON);
            context.register("borrowEventPublisher", SynchronousBorrowEventPublisher.class, SINGLETON);
            context.register("auditListener", AuditListener.class, SINGLETON);
            context.register("noticeListener", NoticeListener.class, SINGLETON);
            context.register("libraryService", LibraryService.class, SINGLETON);
            switch (channel) {
                case EMAIL -> context.register("noticeSender", EmailNoticeSender.class, SINGLETON);
                case SMS -> {
                    context.register("legacySmsClient", LegacySmsClient.class, SINGLETON);
                    context.register("noticeSender", SmsNoticeAdapter.class, SINGLETON);
                }
            }

            context.start();
            BorrowEventPublisher publisher = context.getBean(BorrowEventPublisher.class);
            publisher.addListener(context.getBean(AuditListener.class));
            publisher.addListener(context.getBean(NoticeListener.class));
            return context;
        } catch (RuntimeException | Error failure) {
            try {
                context.close();
            } catch (RuntimeException | Error closeFailure) {
                if (closeFailure != failure) {
                    failure.addSuppressed(closeFailure);
                }
            }
            throw failure;
        }
    }
}
