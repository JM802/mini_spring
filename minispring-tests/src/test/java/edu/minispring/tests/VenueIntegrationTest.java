package edu.minispring.tests;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;
import edu.minispring.venue.Delivery;
import edu.minispring.venue.EmailNoticeSender;
import edu.minispring.venue.VenueAssembly;
import edu.minispring.venue.VenueOperations;
import edu.minispring.venue.VenueStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VenueIntegrationTest {
    private static final String ACTIVITY_ID = "A-801";
    private static final String ROOM = "教学楼 201";
    private static final String LEADER = "小林";

    @Test
    @DisplayName("T14 / V01 场地登记保存记录、返回回执并发送邮件")
    void reservesVenueAndSendsEmailThroughTheContainer() {
        RecordingTraceSink trace = new RecordingTraceSink();

        // 走正式装配入口，让容器创建服务并注入仓储和邮件发送器。
        try (MiniApplicationContext context = VenueAssembly.createContext(trace)) {
            VenueOperations operations = context.getBean(VenueOperations.class);
            VenueStore store = context.getBean(VenueStore.class);
            EmailNoticeSender email = context.getBean(EmailNoticeSender.class);

            assertTrue(store.findAll().isEmpty(), "登记前仓储应为空");
            assertTrue(email.getDeliveries().isEmpty(), "登记前应没有发送记录");

            String receipt = operations.reserve(ACTIVITY_ID, ROOM, LEADER);

            // T14 额外检查这一次业务调用经过日志和计时拦截器。
            assertReservationTrace(trace);

            // V01 比较完整列表，同时验证内容和数量。
            String expectedReceipt = "场地已登记:A-801:教学楼 201";
            assertEquals(expectedReceipt, receipt, "登记回执");
            assertEquals(List.of("A-801:教学楼 201"), store.findAll(), "仓储记录");
            assertEquals(1, operations.getRegisteredCount(), "登记数量");
            assertEquals(List.of(new Delivery(LEADER, expectedReceipt)), email.getDeliveries(),
                    "邮件收件人、内容和发送次数");
        }
    }

    @Test
    @DisplayName("V02 按业务接口两次获取同一个单例代理")
    void returnsTheSameMonitoredSingletonProxy() {
        RecordingTraceSink trace = new RecordingTraceSink();
        try (MiniApplicationContext context = VenueAssembly.createContext(trace)) {
            VenueOperations first = context.getBean(VenueOperations.class);
            VenueOperations second = context.getBean(VenueOperations.class);

            // 单例要求引用相同。再调用第二次获取的对象，检查缓存中的代理仍能拦截。
            assertSame(first, second, "两次获取应返回同一个对象引用");
            assertTrue(Proxy.isProxyClass(second.getClass()), "返回的服务应是 JDK 动态代理");
            second.reserve(ACTIVITY_ID, ROOM, LEADER);

            assertReservationTrace(trace);
        }
    }

    private static void assertReservationTrace(RecordingTraceSink trace) {
        assertEquals(List.of("log-enter", "timer-start", "elapsed-nanos", "timer-end", "log-exit"),
                trace.events, "日志、计时和耗时回调的先后顺序");
        assertEquals(1, trace.elapsedNanos.size(), "耗时应只上报一次");
        assertTrue(trace.elapsedNanos.getFirst() >= 0, "耗时应为非负纳秒数");
    }

    private static final class RecordingTraceSink implements TraceSink {
        private final List<String> events = new ArrayList<>();
        private final List<Long> elapsedNanos = new ArrayList<>();

        @Override
        public void record(String message) {
            events.add(message);
        }

        @Override
        public void recordElapsedNanos(long nanos) {
            // 用测试标记记录回调本身的位置，并单独保存实际耗时。
            events.add("elapsed-nanos");
            elapsedNanos.add(nanos);
        }
    }
}
