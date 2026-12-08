package edu.minispring.core.internal;

import edu.minispring.core.TraceSink;

/**
 * 日志拦截器：位于链首，保证进入与退出事件成对出现。
 */
final class LoggingInterceptor implements MethodInterceptor {
    private final TraceSink sink;

    LoggingInterceptor(TraceSink sink) {
        this.sink = sink;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        sink.record("log-enter");
        try {
            return invocation.proceed();
        } finally {
            sink.record("log-exit");
        }
    }
}
