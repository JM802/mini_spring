package edu.minispring.venue;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.TraceSink;

public final class CustomSinkDemo {
    public static void main(String[] args) {
        // 自己实现日志输出和耗时输出。
        TraceSink sink = new TraceSink() {
            @Override
            public void record(String event) {
                System.out.println("[自定义日志] " + event);
            }

            @Override
            public void recordElapsedNanos(long nanos) {
                System.out.printf("[自定义耗时] %.3f ms%n", nanos / 1_000_000.0);
            }
        };

        // 调用有参装配入口，容器使用上面提供的 TraceSink。
        try (MiniApplicationContext context = VenueAssembly.createContext(sink)) {
            VenueOperations service = context.getBean(VenueOperations.class);
            System.out.println(service.reserve("A-801", "教学楼 201", "小林"));
            System.out.println(service.getRegisteredCount());
        }
    }
}
