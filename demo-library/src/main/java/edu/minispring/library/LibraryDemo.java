package edu.minispring.library;

import edu.minispring.core.MiniApplicationContext;

import java.util.List;

public final class LibraryDemo {
    private LibraryDemo() {}

    public static void main(String[] args) {
        NoticeChannel channel = parseChannel(args);
        try (MiniApplicationContext context = LibraryAssembly.createContext(channel)) {
            Book book = new Book("BK-001", BookStatus.AVAILABLE);
            context.getBean(BookRepository.class).save(book);
            LibraryOperations library = context.getBean(LibraryOperations.class);
            BorrowRecord record = library.borrow(new BorrowRequest("reader-01", ReaderType.STUDENT, book.getId()));
            List<Delivery> deliveries = switch (channel) {
                case EMAIL -> context.getBean(EmailNoticeSender.class).getDeliveries();
                case SMS -> context.getBean(LegacySmsClient.class).getDeliveries();
            };

            System.out.println("借阅记录：" + record);
            System.out.println("图书状态：" + book.getStatus());
            System.out.println(channel + " 通知记录：" + deliveries);
        }
    }

    private static NoticeChannel parseChannel(String[] args) {
        if (args == null || args.length > 1 || (args.length == 1 && args[0] == null)) {
            throw new IllegalArgumentException("Expected no arguments or one notice channel: EMAIL or SMS");
        }
        return args.length == 0 ? NoticeChannel.EMAIL : NoticeChannel.valueOf(args[0]);
    }
}
