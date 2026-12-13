package edu.minispring.library;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LibraryServiceTest {
    private final InMemoryBookRepository books = new InMemoryBookRepository();
    private final InMemoryBorrowRecordStore records = new InMemoryBorrowRecordStore();
    private final BorrowPolicyRouter router = mock(BorrowPolicyRouter.class);
    private final SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
    private final AuditListener audit = new AuditListener();
    private final EmailNoticeSender email = new EmailNoticeSender();

    @Test
    @DisplayName("T15, T16, B03, B06: check and route each borrow, then save and notify once")
    void borrowsForStudentAndTeacher() {
        Book studentBook = addBook("BK-001", BookStatus.AVAILABLE);
        Book teacherBook = addBook("BK-002", BookStatus.AVAILABLE);
        when(router.route(ReaderType.STUDENT)).thenReturn(() -> 14);
        when(router.route(ReaderType.TEACHER)).thenReturn(() -> 30);
        LibraryOperations service = serviceWith(email);
        publisher.addListener(event -> {
            assertSame(event.record(), records.findAll().getLast());
            assertEquals(BookStatus.BORROWED, books.findById(event.record().bookId()).getStatus());
        });

        BorrowRequest student = new BorrowRequest("reader-01", ReaderType.STUDENT, "BK-001");
        BorrowRequest teacher = new BorrowRequest("reader-02", ReaderType.TEACHER, "BK-002");
        BorrowRecord studentRecord = service.borrow(student);
        List<BorrowRecord> firstSnapshot = records.findAll();
        BorrowRecord teacherRecord = service.borrow(teacher);

        InOrder order = inOrder(studentBook, teacherBook, router);
        order.verify(studentBook).requireBorrowable();
        order.verify(router).route(ReaderType.STUDENT);
        order.verify(studentBook).borrow();
        order.verify(teacherBook).requireBorrowable();
        order.verify(router).route(ReaderType.TEACHER);
        order.verify(teacherBook).borrow();
        assertEquals(new BorrowRecord("reader-01", "BK-001", 14), studentRecord);
        assertEquals(new BorrowRecord("reader-02", "BK-002", 30), teacherRecord);
        assertEquals(List.of(studentRecord), firstSnapshot);
        assertThrows(UnsupportedOperationException.class, () -> firstSnapshot.add(teacherRecord));
        assertEquals(List.of(studentRecord, teacherRecord), records.findAll());
        assertEquals(List.of(new BorrowSucceededEvent(student, studentRecord),
                             new BorrowSucceededEvent(teacher, teacherRecord)), audit.getEvents());
        assertEquals(List.of(new Delivery("reader-01", "借阅成功:BK-001:14"),
                             new Delivery("reader-02", "借阅成功:BK-002:30")), email.getDeliveries());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = BookStatus.class, names = {"BORROWED", "MAINTENANCE"})
    @DisplayName("T15, T16, B04, B06: rejection leaves state, records and listeners untouched")
    void rejectsUnavailableBooksBeforeRouting(BookStatus status) {
        Book book = addBook("BK-001", status);
        BookStateException rejection = new BookStateException("Book cannot be borrowed");
        doThrow(rejection).when(book).requireBorrowable();
        LibraryOperations service = serviceWith(email);
        BorrowRequest request = new BorrowRequest("reader-01", ReaderType.STUDENT, "BK-001");

        assertSame(rejection, assertThrows(BookStateException.class, () -> service.borrow(request)));

        verifyNoInteractions(router);
        verify(book, never()).borrow();
        assertSame(book, books.findById("BK-001"));
        assertEquals(status, book.getStatus());
        assertTrue(records.findAll().isEmpty());
        assertTrue(audit.getEvents().isEmpty());
        assertTrue(email.getDeliveries().isEmpty());
    }

    @Test
    @DisplayName("Return delegates to the book without recording or notifying another borrow")
    void returnsBorrowedBookById() {
        Book book = addBook("BK-001", BookStatus.BORROWED);
        LibraryOperations service = serviceWith(email);

        service.returnBook("BK-001");

        verify(book).giveBack();
        assertEquals(BookStatus.AVAILABLE, book.getStatus());
        assertTrue(records.findAll().isEmpty());
        assertTrue(audit.getEvents().isEmpty());
        assertTrue(email.getDeliveries().isEmpty());
        assertThrows(BookNotFoundException.class, () -> service.returnBook("MISSING"));
    }

    @Test
    @DisplayName("X12: SMS failure propagates after state, record and audit have been saved")
    void preservesBorrowWhenSmsFails() {
        Book book = addBook("BK-001", BookStatus.AVAILABLE);
        when(router.route(ReaderType.STUDENT)).thenReturn(() -> 14);
        LegacySmsClient client = mock(LegacySmsClient.class);
        LibraryOperations service = serviceWith(new SmsNoticeAdapter(client));
        BorrowListener laterListener = mock(BorrowListener.class);
        publisher.addListener(laterListener);
        BorrowRequest request = new BorrowRequest("reader-01", ReaderType.STUDENT, "BK-001");
        BorrowRecord expected = new BorrowRecord("reader-01", "BK-001", 14);
        BorrowSucceededEvent expectedEvent = new BorrowSucceededEvent(request, expected);
        when(client.pushText("reader-01", "借阅成功:BK-001:14")).thenAnswer(call -> {
            assertEquals(List.of(expectedEvent), audit.getEvents());
            assertEquals(List.of(expected), records.findAll());
            assertEquals(BookStatus.BORROWED, book.getStatus());
            return false;
        });

        assertThrows(NoticeSendException.class, () -> service.borrow(request));

        verify(client).pushText("reader-01", "借阅成功:BK-001:14");
        verifyNoInteractions(laterListener);
        assertEquals(BookStatus.BORROWED, book.getStatus());
        assertEquals(List.of(expected), records.findAll());
        assertEquals(List.of(expectedEvent), audit.getEvents());
    }

    @Test
    @DisplayName("X15: invalid requests fail before any collaborator is called")
    void validatesBorrowBeforeLookingUpBooks() {
        BookRepository repository = mock(BookRepository.class);
        BorrowRecordStore store = mock(BorrowRecordStore.class);
        BorrowEventPublisher events = mock(BorrowEventPublisher.class);
        LibraryOperations service = new LibraryService(repository, store, router, events);

        assertThrows(IllegalArgumentException.class, () -> service.borrow(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.borrow(new BorrowRequest("reader-01", ReaderType.STUDENT, " \t")));
        assertThrows(IllegalArgumentException.class,
                () -> service.borrow(new BorrowRequest("reader-01", ReaderType.STUDENT, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.borrow(new BorrowRequest(" ", ReaderType.STUDENT, "BK-001")));
        assertThrows(IllegalArgumentException.class,
                () -> service.borrow(new BorrowRequest(null, ReaderType.STUDENT, "BK-001")));
        assertThrows(IllegalArgumentException.class,
                () -> service.borrow(new BorrowRequest("reader-01", null, "BK-001")));
        assertThrows(IllegalArgumentException.class, () -> service.returnBook(" "));
        assertThrows(IllegalArgumentException.class, () -> service.returnBook(null));
        verifyNoInteractions(repository, store, router, events);
    }

    @Test
    @DisplayName("X15: an unknown book ID is reported as a missing book")
    void rejectsUnknownBookWithoutSideEffects() {
        LibraryOperations service = serviceWith(email);

        assertThrows(BookNotFoundException.class,
                () -> service.borrow(new BorrowRequest("reader-01", ReaderType.STUDENT, "MISSING")));

        verifyNoInteractions(router);
        assertTrue(records.findAll().isEmpty());
        assertTrue(audit.getEvents().isEmpty());
        assertTrue(email.getDeliveries().isEmpty());
    }

    private LibraryOperations serviceWith(NoticeSender sender) {
        publisher.addListener(audit);
        publisher.addListener(new NoticeListener(sender));
        return new LibraryService(books, records, router, publisher);
    }

    private Book addBook(String id, BookStatus initialStatus) {
        AtomicReference<BookStatus> status = new AtomicReference<>(initialStatus);
        Book book = mock(Book.class);
        when(book.getId()).thenReturn(id);
        when(book.getStatus()).thenAnswer(call -> status.get());
        doAnswer(call -> {
            status.set(BookStatus.BORROWED);
            return null;
        }).when(book).borrow();
        doAnswer(call -> {
            status.set(BookStatus.AVAILABLE);
            return null;
        }).when(book).giveBack();
        books.save(book);
        return book;
    }
}
