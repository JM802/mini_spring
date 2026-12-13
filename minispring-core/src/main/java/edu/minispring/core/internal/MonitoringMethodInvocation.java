package edu.minispring.core.internal;

import java.lang.reflect.Method;
import java.util.List;

/**
 * 每次代理调用新建的调用上下文，由 {@link #proceed()} 依次推进拦截器链。
 */
final class MonitoringMethodInvocation implements MethodInvocation {
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    private final List<MethodInterceptor> interceptors;
    private int index = -1;

    MonitoringMethodInvocation(Object target, Method method, Object[] arguments, List<MethodInterceptor> interceptors) {
        this.target = target;
        this.method = method;
        this.arguments = arguments;
        this.interceptors = interceptors;
    }

    @Override
    public Object proceed() throws Throwable {
        index++;
        if (index < interceptors.size()) {
            return interceptors.get(index).invoke(this);
        }
        // 链尾执行真实目标，保证一次调用中目标仅执行一次
        // 目标实现类可能为包级可见（非 public），从框架包反射调用需先放开访问检查
        if (!method.canAccess(target)) {
            method.trySetAccessible();
        }
        return method.invoke(target, arguments);
    }

    @Override
    public Method getMethod() {
        return method;
    }

    @Override
    public Object[] getArguments() {
        return arguments;
    }
}
