package edu.minispring.tests;

import edu.minispring.core.BeanAccessStats;
import edu.minispring.core.BeanFactory;
import edu.minispring.core.Component;
import edu.minispring.core.Destroy;
import edu.minispring.core.Init;
import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.Monitored;
import edu.minispring.core.Qualifier;
import edu.minispring.core.ScopeType;
import edu.minispring.core.TraceSink;
import edu.minispring.library.Book;
import edu.minispring.library.BookRepository;
import edu.minispring.library.BookStatus;
import edu.minispring.library.BorrowRecord;
import edu.minispring.library.BorrowRequest;
import edu.minispring.library.LibraryAssembly;
import edu.minispring.library.LibraryOperations;
import edu.minispring.library.NoticeChannel;
import edu.minispring.library.ReaderType;
import edu.minispring.venue.VenueAssembly;
import edu.minispring.venue.VenueOperations;
import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaselineContractTest {
    @Test
    void coreExposesTheAgreedTypes() throws ReflectiveOperationException {
        assertTrue(AutoCloseable.class.isAssignableFrom(MiniApplicationContext.class));
        assertEquals(void.class, MiniApplicationContext.class
                .getMethod("register", String.class, Class.class, ScopeType.class).getReturnType());
        assertEquals(void.class, MiniApplicationContext.class.getMethod("scan", String.class).getReturnType());
        assertEquals(Object.class, BeanFactory.class.getMethod("getBean", Class.class).getReturnType());
        assertEquals(BeanAccessStats.class, MiniApplicationContext.class
                .getMethod("getBeanAccessStats").getReturnType());
        assertEquals(void.class, TraceSink.class
                .getMethod("recordElapsedNanos", long.class).getReturnType());
        assertArrayEquals(new ScopeType[]{ScopeType.SINGLETON, ScopeType.PROTOTYPE}, ScopeType.values());
    }

    @Test
    void annotationTargetsAreAvailableAtRuntime() throws ReflectiveOperationException {
        for (var annotation : List.of(Component.class, Qualifier.class, Init.class, Destroy.class, Monitored.class)) {
            assertEquals(RetentionPolicy.RUNTIME, annotation.getAnnotation(Retention.class).value());
        }
        assertArrayEquals(new ElementType[]{ElementType.TYPE}, Component.class.getAnnotation(Target.class).value());
        assertArrayEquals(new ElementType[]{ElementType.PARAMETER}, Qualifier.class.getAnnotation(Target.class).value());
        for (var annotation : List.of(Init.class, Destroy.class, Monitored.class)) {
            assertArrayEquals(new ElementType[]{ElementType.METHOD}, annotation.getAnnotation(Target.class).value());
        }
        assertEquals(String.class, Qualifier.class.getMethod("value").getReturnType());
    }

    @Test
    void demoAssemblyAndOperationsUseSharedContracts() throws ReflectiveOperationException {
        assertEquals(MiniApplicationContext.class, VenueAssembly.class
                .getMethod("createContext", TraceSink.class).getReturnType());
        assertEquals(String.class, VenueOperations.class
                .getMethod("reserve", String.class, String.class, String.class).getReturnType());
        assertEquals(MiniApplicationContext.class, LibraryAssembly.class
                .getMethod("createContext", NoticeChannel.class, TraceSink.class).getReturnType());
        assertEquals(BorrowRecord.class, LibraryOperations.class
                .getMethod("borrow", BorrowRequest.class).getReturnType());
        assertEquals(Book.class, BookRepository.class.getMethod("findById", String.class).getReturnType());
        assertEquals("BK-001", new BorrowRequest("reader-01", ReaderType.STUDENT, "BK-001").bookId());
        assertEquals(14, new BorrowRecord("reader-01", "BK-001", 14).loanDays());
        assertArrayEquals(new BookStatus[]{BookStatus.AVAILABLE, BookStatus.BORROWED, BookStatus.MAINTENANCE},
                BookStatus.values());
    }
}
