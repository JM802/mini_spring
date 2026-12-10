package edu.minispring.library;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookAndBorrowPolicyTest {

    private static DefaultBorrowPolicyRouter newRouter(StudentPolicy student, TeacherPolicy teacher) {
        return new DefaultBorrowPolicyRouter(student, teacher);
    }

    @Nested
    @DisplayName("B01 借期策略与路由")
    class B01BorrowPolicyRouting {

        @Test
        @DisplayName("B01 学生借期 14 天，教师借期 30 天")
        void policiesReturnExpectedLoanDays() {
            assertEquals(14, new StudentPolicy().loanDays());
            assertEquals(30, new TeacherPolicy().loanDays());
        }

        @Test
        @DisplayName("B01 按身份路由到对应的策略实例")
        void routerReturnsMatchingPolicyInstance() {
            StudentPolicy student = new StudentPolicy();
            TeacherPolicy teacher = new TeacherPolicy();
            BorrowPolicyRouter router = newRouter(student, teacher);

            assertSame(student, router.route(ReaderType.STUDENT));
            assertSame(teacher, router.route(ReaderType.TEACHER));
        }

        @Test
        @DisplayName("B01 route(null) 抛 IllegalArgumentException")
        void routerRejectsNullReaderType() {
            BorrowPolicyRouter router = newRouter(new StudentPolicy(), new TeacherPolicy());

            assertThrows(IllegalArgumentException.class, () -> router.route(null));
        }
    }

    @Nested
    @DisplayName("B02 借阅状态校验")
    class B02BorrowStateCheck {

        @Test
        @DisplayName("B02 AVAILABLE 可借，借出后变为 BORROWED")
        void availableBookCanBeBorrowed() {
            Book book = new Book("book-1", BookStatus.AVAILABLE);

            assertDoesNotThrow(book::requireBorrowable);
            assertEquals(BookStatus.AVAILABLE, book.getStatus());

            book.borrow();
            assertEquals(BookStatus.BORROWED, book.getStatus());
        }

        @Test
        @DisplayName("B02 BORROWED 拒绝借阅且状态不变")
        void borrowedBookRejectsBorrow() {
            Book book = new Book("book-2", BookStatus.BORROWED);

            assertThrows(BookStateException.class, book::requireBorrowable);
            assertThrows(BookStateException.class, book::borrow);
            assertEquals(BookStatus.BORROWED, book.getStatus());
        }

        @Test
        @DisplayName("B02 MAINTENANCE 拒绝借阅且状态不变")
        void maintenanceBookRejectsBorrow() {
            Book book = new Book("book-3", BookStatus.MAINTENANCE);

            assertThrows(BookStateException.class, book::requireBorrowable);
            assertThrows(BookStateException.class, book::borrow);
            assertEquals(BookStatus.MAINTENANCE, book.getStatus());
        }
    }

    @Nested
    @DisplayName("B05 归还状态校验")
    class B05GiveBackStateCheck {

        @Test
        @DisplayName("B05 BORROWED 归还后 AVAILABLE，可再次借出")
        void borrowedBookCanBeReturnedAndBorrowedAgain() {
            Book book = new Book("book-4", BookStatus.BORROWED);

            book.giveBack();
            assertEquals(BookStatus.AVAILABLE, book.getStatus());

            assertDoesNotThrow(book::requireBorrowable);
            book.borrow();
            assertEquals(BookStatus.BORROWED, book.getStatus());
        }

        @Test
        @DisplayName("B05 AVAILABLE 归还被拒绝且状态不变")
        void availableBookRejectsGiveBack() {
            Book book = new Book("book-5", BookStatus.AVAILABLE);

            assertThrows(BookStateException.class, book::giveBack);
            assertEquals(BookStatus.AVAILABLE, book.getStatus());
        }

        @Test
        @DisplayName("B05 MAINTENANCE 归还被拒绝且状态不变")
        void maintenanceBookRejectsGiveBack() {
            Book book = new Book("book-6", BookStatus.MAINTENANCE);

            assertThrows(BookStateException.class, book::giveBack);
            assertEquals(BookStatus.MAINTENANCE, book.getStatus());
        }
    }

    @Nested
    @DisplayName("X15 辅助：Book 构造校验")
    class BookConstructionValidation {

        @Test
        @DisplayName("X15 null id 抛 IllegalArgumentException")
        void nullIdIsRejected() {
            assertThrows(IllegalArgumentException.class, () -> new Book(null, BookStatus.AVAILABLE));
        }

        @Test
        @DisplayName("X15 空白 id 抛 IllegalArgumentException")
        void blankIdIsRejected() {
            assertThrows(IllegalArgumentException.class, () -> new Book("  ", BookStatus.AVAILABLE));
            assertThrows(IllegalArgumentException.class, () -> new Book("", BookStatus.AVAILABLE));
        }

        @Test
        @DisplayName("X15 null status 抛 IllegalArgumentException")
        void nullStatusIsRejected() {
            assertThrows(IllegalArgumentException.class, () -> new Book("book-7", null));
        }
    }
}
