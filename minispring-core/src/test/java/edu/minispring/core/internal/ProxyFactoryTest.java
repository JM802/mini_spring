package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;
import edu.minispring.core.Monitored;
import edu.minispring.core.TraceSink;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProxyFactoryTest {

    interface GreetingOperations {
        String greet(String name);

        String plain();
    }

    interface SelfCallingOperations extends GreetingOperations {
        String helper(String name);
    }

    private static final class RecordingTraceSink implements TraceSink {
        private final List<String> events = new ArrayList<>();
        private final List<Long> elapsedNanos = new ArrayList<>();

        @Override
        public void record(String message) {
            events.add(message);
        }

        @Override
        public void recordElapsedNanos(long elapsedNanos) {
            this.elapsedNanos.add(elapsedNanos);
        }
    }

    private static final class MonitoredGreeting implements GreetingOperations {
        private final TraceSink sink;
        private int greetCalls;

        private MonitoredGreeting(TraceSink sink) {
            this.sink = sink;
        }

        @Monitored
        @Override
        public String greet(String name) {
            greetCalls++;
            sink.record("target");
            return "hello " + name;
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class ThrowingGreeting implements GreetingOperations {
        private final TraceSink sink;
        private final RuntimeException failure;

        private ThrowingGreeting(TraceSink sink, RuntimeException failure) {
            this.sink = sink;
            this.failure = failure;
        }

        @Monitored
        @Override
        public String greet(String name) {
            sink.record("target");
            throw failure;
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class SelfCallingGreeting implements SelfCallingOperations {
        private final TraceSink sink;
        private int greetCalls;
        private int helperCalls;

        private SelfCallingGreeting(TraceSink sink) {
            this.sink = sink;
        }

        @Monitored
        @Override
        public String greet(String name) {
            greetCalls++;
            sink.record("target");
            return this.helper(name);
        }

        @Monitored
        @Override
        public String helper(String name) {
            helperCalls++;
            sink.record("helper-target");
            return "hi " + name;
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class PlainGreeting implements GreetingOperations {
        @Override
        public String greet(String name) {
            return "hello " + name;
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class NoInterfaceMonitored {
        @Monitored
        public String greet() {
            return "hello";
        }
    }

    @Test
    @DisplayName("T09 接口代理按 log-enter、timer-start、target、timer-end、log-exit 执行，目标一次，耗时一次且非负")
    void t09MonitoredInvocationProducesFullTrace() {
        RecordingTraceSink sink = new RecordingTraceSink();
        MonitoredGreeting target = new MonitoredGreeting(sink);
        ProxyFactory factory = new ProxyFactory(sink);

        Object enhanced = factory.enhance("greeting", target);

        assertNotSame(target, enhanced);
        assertInstanceOf(GreetingOperations.class, enhanced);
        assertEquals("hello 小林", ((GreetingOperations) enhanced).greet("小林"));
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), sink.events);
        assertEquals(1, target.greetCalls);
        assertEquals(1, sink.elapsedNanos.size());
        assertTrue(sink.elapsedNanos.get(0) >= 0L);
    }

    @Test
    @DisplayName("T10 目标运行时异常原样传播，timer-end 与 log-exit 仍按序出现且耗时报告一次")
    void t10RuntimeExceptionPropagatesUnchanged() {
        RecordingTraceSink sink = new RecordingTraceSink();
        IllegalStateException failure = new IllegalStateException("boom");
        ThrowingGreeting target = new ThrowingGreeting(sink, failure);
        GreetingOperations proxy = (GreetingOperations) new ProxyFactory(sink).enhance("throwing", target);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> proxy.greet("小林"));

        assertSame(failure, thrown);
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), sink.events);
        assertEquals(1, sink.elapsedNanos.size());
    }

    @Test
    @DisplayName("X05 存在 @Monitored 方法但没有业务接口时抛 BeanCreationException")
    void x05MonitoredWithoutInterfacesFails() {
        RecordingTraceSink sink = new RecordingTraceSink();
        NoInterfaceMonitored target = new NoInterfaceMonitored();

        BeanCreationException thrown = assertThrows(BeanCreationException.class,
                () -> new ProxyFactory(sink).enhance("noInterface", target));

        assertTrue(thrown.getMessage().contains("noInterface"));
        assertTrue(thrown.getMessage().contains(NoInterfaceMonitored.class.getName()));
        assertTrue(sink.events.isEmpty());
    }

    @Test
    @DisplayName("X10 受监控方法直接调用会增强，自调用不额外增强，未标注与 Object 方法不增强")
    void x10UnmonitoredSelfCallAndObjectMethodsAreNotEnhanced() {
        RecordingTraceSink sink = new RecordingTraceSink();
        SelfCallingGreeting target = new SelfCallingGreeting(sink);
        SelfCallingOperations proxy = assertInstanceOf(SelfCallingOperations.class,
                new ProxyFactory(sink).enhance("selfCalling", target));

        assertEquals("plain", proxy.plain());
        assertTrue(sink.events.isEmpty(), "未标注的接口方法不应产生拦截事件");

        proxy.toString();
        proxy.hashCode();
        proxy.equals(proxy);
        assertTrue(sink.events.isEmpty(), "Object 方法不应产生拦截事件");
        assertTrue(sink.elapsedNanos.isEmpty());

        // 正向对照：helper 本身是可增强的接口方法，外部直接经代理调用应触发完整链。
        assertEquals("hi 对照", proxy.helper("对照"));
        assertEquals(1, target.helperCalls);
        assertEquals(0, target.greetCalls);
        assertEquals(List.of("log-enter", "timer-start", "helper-target", "timer-end", "log-exit"), sink.events);
        assertEquals(1, sink.elapsedNanos.size());
        assertTrue(sink.elapsedNanos.getFirst() >= 0L);

        // 清空观测记录，保留调用次数。greet 内通过 this.helper 自调用时只应经过一层代理。
        sink.events.clear();
        sink.elapsedNanos.clear();
        assertEquals("hi 甲", proxy.greet("甲"));
        assertEquals(2, target.helperCalls, "自调用直接执行目标方法");
        assertEquals(1, target.greetCalls);
        assertEquals(List.of("log-enter", "timer-start", "target", "helper-target", "timer-end", "log-exit"),
                sink.events);
        assertEquals(1, sink.elapsedNanos.size(), "自调用不应新增耗时拦截");

        assertEquals("hi 乙", proxy.greet("乙"));
        assertEquals(2, target.greetCalls);
        assertEquals(3, target.helperCalls);
        assertEquals(List.of(
                "log-enter", "timer-start", "target", "helper-target", "timer-end", "log-exit",
                "log-enter", "timer-start", "target", "helper-target", "timer-end", "log-exit"), sink.events);
        assertEquals(2, sink.elapsedNanos.size());
        assertTrue(sink.elapsedNanos.stream().allMatch(nanos -> nanos >= 0L));
    }

    @Test
    @DisplayName("代理识别祖先的业务接口，监控以最具体的实现方法为准")
    void resolvesMonitoringOnInheritedAndOverriddenMethods() {
        RecordingTraceSink sink = new RecordingTraceSink();
        ProxyFactory factory = new ProxyFactory(sink);
        GreetingOperations inherited = assertInstanceOf(GreetingOperations.class,
                factory.enhance("inherited", new InheritedMonitoredGreeting()));

        assertEquals("base 小林", inherited.greet("小林"));
        List<String> trace = List.of("log-enter", "timer-start", "timer-end", "log-exit");
        assertEquals(trace, sink.events);
        assertEquals(1, sink.elapsedNanos.size());

        GreetingOperations overridden = assertInstanceOf(GreetingOperations.class,
                factory.enhance("overridden", new UnannotatedGreetingOverride()));
        sink.events.clear();
        sink.elapsedNanos.clear();

        assertEquals("override 小林", overridden.greet("小林"));
        assertTrue(sink.events.isEmpty(), "未标注的覆写方法不应沿用祖先的监控");
        assertTrue(sink.elapsedNanos.isEmpty());

        assertEquals("plain", overridden.plain());
        assertEquals(trace, sink.events, "另一个继承的受监控方法仍应经过代理");
        assertEquals(1, sink.elapsedNanos.size());
    }

    static class MonitoredGreetingParent implements GreetingOperations {
        @Override
        @Monitored
        public String greet(String name) {
            return "base " + name;
        }

        @Override
        @Monitored
        public String plain() {
            return "plain";
        }
    }

    static final class InheritedMonitoredGreeting extends MonitoredGreetingParent {
    }

    static final class UnannotatedGreetingOverride extends MonitoredGreetingParent {
        @Override
        public String greet(String name) {
            return "override " + name;
        }
    }

    @Test
    @DisplayName("无 @Monitored 可达方法时返回原对象，不做无意义包装")
    void returnedOriginalWhenNoMonitoredMethod() {
        RecordingTraceSink sink = new RecordingTraceSink();
        PlainGreeting target = new PlainGreeting();

        Object enhanced = new ProxyFactory(sink).enhance("plainGreeting", target);

        assertSame(target, enhanced);
        assertTrue(sink.events.isEmpty());
    }

    interface DefaultMonitoredOperations {
        @Monitored
        default String salute() {
            return "default-salute";
        }

        String plain();
    }

    private static final class UsesDefaultMethod implements DefaultMonitoredOperations {
        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class OverridesWithoutAnnotation implements DefaultMonitoredOperations {
        @Override
        public String salute() {
            return "override-without-annotation";
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    private static final class OverridesWithAnnotation implements DefaultMonitoredOperations {
        @Monitored
        @Override
        public String salute() {
            return "override-with-annotation";
        }

        @Override
        public String plain() {
            return "plain";
        }
    }

    @Test
    @DisplayName("注解仅在接口 default 方法、实现类未覆写时不增强，返回原对象")
    void defaultMethodAnnotationAloneDoesNotEnhance() {
        RecordingTraceSink sink = new RecordingTraceSink();
        UsesDefaultMethod target = new UsesDefaultMethod();

        Object enhanced = new ProxyFactory(sink).enhance("usesDefault", target);

        assertSame(target, enhanced);
        assertTrue(sink.events.isEmpty());
    }

    @Test
    @DisplayName("实现类覆写 default 且未标注 @Monitored 时不增强，以实现方法注解为准")
    void overrideWithoutAnnotationWinsOverInterfaceDefault() {
        RecordingTraceSink sink = new RecordingTraceSink();
        OverridesWithoutAnnotation target = new OverridesWithoutAnnotation();

        Object enhanced = new ProxyFactory(sink).enhance("overrideNoAnno", target);

        assertSame(target, enhanced);
        assertTrue(sink.events.isEmpty());
    }

    @Test
    @DisplayName("实现类覆写并标注 @Monitored 时增强，按完整轨迹执行")
    void overrideWithAnnotationIsEnhanced() {
        RecordingTraceSink sink = new RecordingTraceSink();
        OverridesWithAnnotation target = new OverridesWithAnnotation();
        DefaultMonitoredOperations proxy = (DefaultMonitoredOperations) new ProxyFactory(sink).enhance("overrideAnno", target);

        assertEquals("override-with-annotation", proxy.salute());
        assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), sink.events);
    }
}
