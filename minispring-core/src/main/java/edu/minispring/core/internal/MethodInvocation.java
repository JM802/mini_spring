package edu.minispring.core.internal;

import java.lang.reflect.Method;

public interface MethodInvocation {
    Object proceed() throws Throwable;
    Method getMethod();
    Object[] getArguments();

}
