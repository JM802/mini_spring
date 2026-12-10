package edu.minispring.venue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VenueServiceTest {

    @Test
    @DisplayName("V01 场地登记保存记录、返回回执、增加计数并同步发送一条通知")
    void reservesVenueAndSendsNoticeWithReadOnlySnapshots() {
        VenueStore store = new VenueStore();
        RecordingNoticeSender stubSender = new RecordingNoticeSender();
        VenueService stubbedService = new VenueService(store, stubSender);

        String receipt = stubbedService.reserve("A-801", "教学楼 201", "小林");

        String expectedRecord = "A-801:教学楼 201";
        String expectedReceipt = "场地已登记:A-801:教学楼 201";
        assertEquals(expectedReceipt, receipt);
        assertEquals(1, stubbedService.getRegisteredCount());
        assertEquals(List.of(expectedRecord), store.findAll());
        assertEquals(List.of(new Delivery("小林", expectedReceipt)), stubSender.deliveries);
        assertThrows(UnsupportedOperationException.class, () -> store.findAll().add("tamper"));

        VenueStore emailStore = new VenueStore();
        EmailNoticeSender emailSender = new EmailNoticeSender();
        VenueService emailService = new VenueService(emailStore, emailSender);

        String emailReceipt = emailService.reserve("A-801", "教学楼 201", "小林");
        assertEquals(expectedReceipt, emailReceipt);
        assertEquals(1, emailService.getRegisteredCount());
        assertEquals(List.of(new Delivery("小林", expectedReceipt)), emailSender.getDeliveries());
        assertThrows(UnsupportedOperationException.class,
                () -> emailSender.getDeliveries().add(new Delivery("x", "y")));
    }

    @Test
    @DisplayName("X14 通知失败时仓储已保留当前记录、原异常对象原样传播且通知仅尝试一次")
    void preservesSavedRecordAndPropagatesExactExceptionWhenNoticeFails() {
        VenueStore store = new VenueStore();
        RuntimeException noticeFailure = new IllegalStateException("notice gateway down");
        RecordingFailingNoticeSender failingSender = new RecordingFailingNoticeSender(store, noticeFailure);
        VenueService service = new VenueService(store, failingSender);

        assertEquals(0, service.getRegisteredCount());

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> service.reserve("A-801", "教学楼 201", "小林"));

        assertSame(noticeFailure, thrown);
        assertEquals(List.of("A-801:教学楼 201"), failingSender.observedRecordsAtSend);
        assertEquals(1, service.getRegisteredCount());
        assertEquals(1, failingSender.attempts);
    }

    private static final class RecordingNoticeSender implements NoticeSender {
        private final List<Delivery> deliveries = new ArrayList<>();

        @Override
        public void send(String recipient, String message) {
            deliveries.add(new Delivery(recipient, message));
        }
    }

    private static final class RecordingFailingNoticeSender implements NoticeSender {
        private final VenueStore store;
        private final RuntimeException failure;
        private int attempts;
        private List<String> observedRecordsAtSend = List.of();

        RecordingFailingNoticeSender(VenueStore store, RuntimeException failure) {
            this.store = store;
            this.failure = failure;
        }

        @Override
        public void send(String recipient, String message) {
            attempts++;
            observedRecordsAtSend = store.findAll();
            throw failure;
        }
    }
}
