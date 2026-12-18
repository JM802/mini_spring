package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;
import edu.minispring.core.Monitored;
import edu.minispring.core.TraceSink;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 基于 JDK 接口代理的增强器：只增强接口可达且实现方法标注 {@link Monitored} 的 public 方法。
 */
public class ProxyFactory implements BeanEnhancer {
    private final TraceSink sink;

    public ProxyFactory(TraceSink sink) {
        this.sink = sink;
    }

    // 创建代理对象
    @Override
    public Object enhance(String name, Object target) {
        Class<?> targetClass = target.getClass();// 获取原始bean对象的类(已经创建好的bean)
        List<Class<?>> interfaces = collectInterfaces(targetClass);// 收集和bean相同的接口
        // jdk不能处理的代理但存在其他在类单独申明的代理
        if (interfaces.isEmpty()) {
            if (hasPublicMonitoredMethod(targetClass)) {
                throw new BeanCreationException("Bean '" + name + "' (" + targetClass.getName()
                        + ") 存在 @Monitored 方法但没有业务接口，无法使用 JDK 接口代理增强");
            }
            return target;
        }
        // 没有jdk能够处理的接口代理，无法代理跳过
        if (!hasMonitoredReachableMethod(targetClass, interfaces)) {
            return target;
        }
        // 创建代理对象
        return Proxy.newProxyInstance(targetClass.getClassLoader(), interfaces.toArray(new Class<?>[0]),
                new MonitoringInvocationHandler(target));
    }

    /**
     * 收集目标类及其全部祖先实现的接口，去重并保持声明顺序。
     */
    // 找所有父类
    private static List<Class<?>> collectInterfaces(Class<?> type) {
        Set<Class<?>> collected = new LinkedHashSet<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            collectInterfacesOf(current, collected);
        }
        return new ArrayList<>(collected);
    }

    // 递归收集所有接口，这里递归会一直往上递归父类
    private static void collectInterfacesOf(Class<?> type, Set<Class<?>> collected) {
        for (Class<?> each : type.getInterfaces()) {
            if (collected.add(each)) {
                collectInterfacesOf(each, collected);
            }
        }
    }

    /**
     * 判断类是否存在可被增强的 public 实例方法标注：用于无接口时的 X05 报错。
     */

    // 检查目标类有没有代理需求，检查所有public,不要求接口
    private static boolean hasPublicMonitoredMethod(Class<?> type) {
        for (Method method : type.getMethods()) {
            if (method.getDeclaringClass() == Object.class) {
                continue;
            }
            if (Modifier.isStatic(method.getModifiers()) || method.isBridge() || method.isSynthetic()) {
                continue;
            }
            // 有Monitored注解
            if (method.isAnnotationPresent(Monitored.class)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 接口方法映射到最具体的 public 实现方法后，是否存在 {@link Monitored} 标注。
     */
    // 只检查目标类有没有JDK 动态代理能够实现的代理需求，jdk只能处理接口的代理
    private static boolean hasMonitoredReachableMethod(Class<?> targetClass, List<Class<?>> interfaces) {
        for (Class<?> each : interfaces) {
            for (Method method : each.getMethods()) {
                if (isMonitoredImplementation(resolveImplementationMethod(targetClass, method))) {
                    return true;
                }
            }
        }
        return false;
    }

    // 通过方法名称和参数类型，反射找到真正的实现方法
    private static Method resolveImplementationMethod(Class<?> targetClass, Method method) {
        try {
            return targetClass.getMethod(method.getName(), method.getParameterTypes());// 反射获取具体的方法
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * 判定解析到的实现方法是否为“实现类方法”且标注了 {@link Monitored}。
     * 注解以最具体的 public 实现方法为准：只有声明在实现类（或祖先类）上的方法才计入增强；
     * 未在实现类覆写、仅由接口 default 方法携带的注解属于接口而非实现方法，不计入增强。
     */
    // 检查具体方法是否声明Monitored
    private static boolean isMonitoredImplementation(Method implementation) {
        return implementation != null
                && !implementation.getDeclaringClass().isInterface()
                && implementation.isAnnotationPresent(Monitored.class);
    }

    private final class MonitoringInvocationHandler implements InvocationHandler {
        private final Object target;// 注入真实的bean对象

        private MonitoringInvocationHandler(Object target) {
            this.target = target;
        }

        // 用户传入具体方法和args
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            Method implementation = resolveImplementationMethod(target.getClass(), method);
            try {
                if (isMonitoredImplementation(implementation)) {
                    MethodInvocation invocation = new MonitoringMethodInvocation(target, implementation, args,
                            List.of(new LoggingInterceptor(sink), new TimingInterceptor(sink)));
                    return invocation.proceed();
                }
                // 未标注的接口方法与 Object 的 equals/hashCode/toString 直接透传，不产生拦截事件
                return method.invoke(target, args);
            } catch (InvocationTargetException e) {
                // 解包反射包装，保证目标运行时异常按原对象传播
                throw e.getCause();
            }
        }
    }
}
