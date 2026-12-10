package edu.minispring.tests;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;
import edu.minispring.library.AuditListener;
import edu.minispring.library.Book;
import edu.minispring.library.BookRepository;
import edu.minispring.library.BookStateException;
import edu.minispring.library.BookStatus;
import edu.minispring.library.BorrowRecord;
import edu.minispring.library.BorrowRecordStore;
import edu.minispring.library.BorrowRequest;
import edu.minispring.library.BorrowSucceededEvent;
import edu.minispring.library.Delivery;
import edu.minispring.library.EmailNoticeSender;
import edu.minispring.library.LegacySmsClient;
import edu.minispring.library.LibraryAssembly;
import edu.minispring.library.LibraryOperations;
import edu.minispring.library.NoticeChannel;
import edu.minispring.library.ReaderType;
import edu.minispring.library.SmsNoticeAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LibraryIntegrationTest {
    private static final String BOOK_ID = "BK-001";
    private static final BorrowRequest STUDENT_REQUEST = new BorrowRequest("reader-01", ReaderType.STUDENT, BOOK_ID);
    private static final BorrowRequest TEACHER_REQUEST = new BorrowRequest("teacher-01", ReaderType.TEACHER, BOOK_ID);

    @Test
    @DisplayName("L01 / L06 / B07 / T18 邮件渠道下学生借书并触发代理")
    void studentBorrowsThroughMonitoredServiceAndReceivesEmail() {
        RecordingTraceSink trace = new RecordingTraceSink();
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL, trace)) {
            seedBook(context, BookStatus.AVAILABLE);
            LibraryOperations operations = context.getBean(LibraryOperations.class);
            assertTrue(Proxy.isProxyClass(operations.getClass()), "容器应按业务接口返回 JDK 代理");
            EmailNoticeSender email = assertInstanceOf(EmailNoticeSender.class, context.getBean("noticeSender"));

            BorrowRecord result = operations.borrow(STUDENT_REQUEST);

            // 返回时记录、审计和通知都应已经完成，完整列表同时验证次数。
            assertSuccessfulBorrow(context, STUDENT_REQUEST, result, 14);
            assertSingleDelivery(email.getDeliveries(), STUDENT_REQUEST, 14);
            assertBorrowTrace(trace);
        }
    }

    @Test
    @DisplayName("L02 教师借书的借期为 30 天")
    void teacherBorrowsForThirtyDays() {
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            seedBook(context, BookStatus.AVAILABLE);
            LibraryOperations operations = context.getBean(LibraryOperations.class);
            EmailNoticeSender email = context.getBean(EmailNoticeSender.class);

            BorrowRecord result = operations.borrow(TEACHER_REQUEST);

            assertSuccessfulBorrow(context, TEACHER_REQUEST, result, 30);
            assertSingleDelivery(email.getDeliveries(), TEACHER_REQUEST, 30);
        }
    }

    @Test
    @DisplayName("L03 重复借阅被拒绝且原借阅记录、审计和通知不变")
    void rejectsBorrowingAnAlreadyBorrowedBook() {
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            seedBook(context, BookStatus.AVAILABLE);
            LibraryOperations operations = context.getBean(LibraryOperations.class);
            EmailNoticeSender email = context.getBean(EmailNoticeSender.class);

            BorrowRecord first = operations.borrow(STUDENT_REQUEST);
            assertSuccessfulBorrow(context, STUDENT_REQUEST, first, 14);
            assertSingleDelivery(email.getDeliveries(), STUDENT_REQUEST, 14);

            assertThrows(BookStateException.class, () -> operations.borrow(TEACHER_REQUEST));

            assertSuccessfulBorrow(context, STUDENT_REQUEST, first, 14);
            assertSingleDelivery(email.getDeliveries(), STUDENT_REQUEST, 14);
        }
    }

    @Test
    @DisplayName("L04 维修中的图书拒绝借出")
    void rejectsBorrowingABookUnderMaintenance() {
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            BookRepository books = seedBook(context, BookStatus.MAINTENANCE);
            LibraryOperations operations = context.getBean(LibraryOperations.class);

            assertThrows(BookStateException.class, () -> operations.borrow(STUDENT_REQUEST));

            assertEquals(BookStatus.MAINTENANCE, books.findById(BOOK_ID).getStatus());
            assertNoBorrowSideEffects(context);
        }
    }

    @Test
    @DisplayName("L05 已借出的图书归还后可以再次借出")
    void returnsBorrowedBookAndMakesItAvailableForTheNextLoan() {
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            BookRepository books = seedBook(context, BookStatus.BORROWED);
            LibraryOperations operations = context.getBean(LibraryOperations.class);

            operations.returnBook(BOOK_ID);

            assertEquals(BookStatus.AVAILABLE, books.findById(BOOK_ID).getStatus(), "归还后应恢复可借");
            BorrowRecord result = operations.borrow(STUDENT_REQUEST);
            assertSuccessfulBorrow(context, STUDENT_REQUEST, result, 14);
        }
    }

    @ParameterizedTest(name = "L05 {0} 状态禁止归还")
    @EnumSource(value = BookStatus.class, names = {"AVAILABLE", "MAINTENANCE"})
    void rejectsReturningABookThatIsNotBorrowed(BookStatus originalStatus) {
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            BookRepository books = seedBook(context, originalStatus);
            LibraryOperations operations = context.getBean(LibraryOperations.class);

            assertThrows(BookStateException.class, () -> operations.returnBook(BOOK_ID));

            assertEquals(originalStatus, books.findById(BOOK_ID).getStatus(), "失败后原状态应保留");
            assertNoBorrowSideEffects(context);
        }
    }

    @Test
    @DisplayName("L07 / T18 短信渠道借书时向旧短信客户端发送一次")
    void studentBorrowsThroughMonitoredServiceAndReceivesSms() {
        RecordingTraceSink trace = new RecordingTraceSink();
        // 使用独立容器切换通知配置，再执行和邮件场景相同的借阅请求。
        try (MiniApplicationContext context = LibraryAssembly.createContext(NoticeChannel.SMS, trace)) {
            seedBook(context, BookStatus.AVAILABLE);
            LibraryOperations operations = context.getBean(LibraryOperations.class);
            assertInstanceOf(SmsNoticeAdapter.class, context.getBean("noticeSender"));
            LegacySmsClient sms = context.getBean(LegacySmsClient.class);

            BorrowRecord result = operations.borrow(STUDENT_REQUEST);

            assertSuccessfulBorrow(context, STUDENT_REQUEST, result, 14);
            assertSingleDelivery(sms.getDeliveries(), STUDENT_REQUEST, 14);
            assertBorrowTrace(trace);
        }
    }

    private static BookRepository seedBook(MiniApplicationContext context, BookStatus status) {
        // 装配入口返回空仓储，由各测试放入自己需要的图书状态。
        BookRepository books = context.getBean(BookRepository.class);
        books.save(new Book(BOOK_ID, status));
        return books;
    }

    private static void assertSuccessfulBorrow(MiniApplicationContext context, BorrowRequest request,
                                               BorrowRecord result, int expectedLoanDays) {
        BorrowRecord expected = new BorrowRecord(request.readerId(), request.bookId(), expectedLoanDays);
        assertEquals(expected, result, "借阅回执");
        assertEquals(BookStatus.BORROWED, context.getBean(BookRepository.class).findById(request.bookId()).getStatus(),
                "借出后的图书状态");
        assertEquals(List.of(expected), context.getBean(BorrowRecordStore.class).findAll(), "借阅记录");
        assertEquals(List.of(new BorrowSucceededEvent(request, expected)), context.getBean(AuditListener.class).getEvents(),
                "审计应收到一次与借阅结果一致的事件");
    }

    private static void assertSingleDelivery(List<Delivery> deliveries, BorrowRequest request, int expectedLoanDays) {
        String expectedMessage = "借阅成功:" + request.bookId() + ":" + expectedLoanDays;
        assertEquals(List.of(new Delivery(request.readerId(), expectedMessage)), deliveries,
                "收件人、消息内容和发送次数");
    }

    private static void assertNoBorrowSideEffects(MiniApplicationContext context) {
        assertTrue(context.getBean(BorrowRecordStore.class).findAll().isEmpty(), "借阅记录应仍为空");
        assertTrue(context.getBean(AuditListener.class).getEvents().isEmpty(), "不应产生成功事件");
        assertTrue(context.getBean(EmailNoticeSender.class).getDeliveries().isEmpty(), "不应发送借阅通知");
    }

    private static void assertBorrowTrace(RecordingTraceSink trace) {
        assertEquals(List.of("log-enter", "timer-start", "elapsed-nanos", "timer-end", "log-exit"),
                trace.events, "借阅调用的日志和计时顺序");
        assertEquals(1, trace.elapsedNanos.size(), "耗时应只上报一次");
        assertTrue(trace.elapsedNanos.getFirst() >= 0, "耗时应为非负纳秒数");
    }

    private static final class RecordingTraceSink implements TraceSink {
        private final List<String> events = new ArrayList<>();
        private final List<Long> elapsedNanos = new ArrayList<>();

        @Override
        public void record(String entry) {
            events.add(entry);
        }

        @Override
        public void recordElapsedNanos(long nanos) {
            // 回调在 timer-end 之前发生，标记用于验证该顺序。
            events.add("elapsed-nanos");
            elapsedNanos.add(nanos);
        }
    }
}
