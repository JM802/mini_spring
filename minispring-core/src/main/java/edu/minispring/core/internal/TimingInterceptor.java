package edu.minispring.core.internal;

import edu.minispring.core.TraceSink;

/**
 * 耗时拦截器：位于日志拦截器内侧，正常与异常退出都上报一次耗时。
 */
final class TimingInterceptor implements MethodInterceptor {
    private final TraceSink sink;

    TimingInterceptor(TraceSink sink) {
        this.sink = sink;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        sink.record("timer-start");
        long start = System.nanoTime();
        try {
            return invocation.proceed();
        } finally {
            long elapsed = System.nanoTime() - start;
            // 先上报耗时，再记录 timer-end
            sink.recordElapsedNanos(elapsed);
            sink.record("timer-end");
        }
    }
}
