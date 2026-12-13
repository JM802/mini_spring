package edu.minispring.core;

import edu.minispring.core.internal.ProxyFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * 回归测试：包级可见（非 public）的具体类位于与框架不同的包中时，
 * 经业务接口代理调用 public 受监控方法不应因反射访问权限失败。
 * 本测试类位于 edu.minispring.core，目标类也在该包；ProxyFactory 位于 edu.minispring.core.internal，
 * 两者不同包，从而复现“跨包反射访问包级可见类”的边界。
 */
class ProxyFactoryPackageAccessTest {

    interface Greeting {
        String greet(String name);
    }

    // 包级可见的具体类，具有唯一 public 构造器
    static class PackagePrivateGreeting implements Greeting {
        private final TraceSink sink;

        public PackagePrivateGreeting(TraceSink sink) {
            this.sink = sink;
        }

        @Monitored
        @Override
        public String greet(String name) {
            sink.record("target");
            return "hello " + name;
        }
    }

    private static final class RecordingTraceSink implements TraceSink {
        private final List<String> events = new ArrayList<>();

        @Override
        public void record(String message) {
            events.add(message);
        }
    }

    @Test
    @DisplayName("包级可见目标类跨包经接口代理调用受监控方法正常执行")
    void monitoredCallOnPackagePrivateTargetSucceeds() {
        RecordingTraceSink sink = new RecordingTraceSink();
        Greeting target = new PackagePrivateGreeting(sink);

        Object enhanced = new ProxyFactory(sink).enhance("packagePrivate", target);

        assertNotSame(target, enhanced);
        assertInstanceOf(Greeting.class, enhanced);
        assertEquals("hello 小林", ((Greeting) enhanced).greet("小林"));
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), sink.events);
    }
}
