package edu.minispring.core;

import edu.minispring.core.internal.BeanDefinition;
import edu.minispring.core.internal.BeanDefinitionRegistry;
import edu.minispring.core.internal.ComponentScanner;
import edu.minispring.core.internal.DefaultBeanFactory;
import edu.minispring.core.internal.ManagedBeanFactory;
import edu.minispring.core.internal.MetricsBeanFactory;
import edu.minispring.core.internal.ProxyFactory;
import java.util.Objects;
import java.util.function.Function;
import java.util.logging.Logger;

//外观模式
public final class MiniApplicationContext implements AutoCloseable {
    private enum State {
        NEW, RUNNING, CLOSED
    }

    private State state = State.NEW;
    private final BeanDefinitionRegistry registry = new BeanDefinitionRegistry(); // beandefinition bean的注册
    private final ManagedBeanFactory raw; // 创建和获取bean
    private final MetricsBeanFactory metrics; // 获取bean成功失败次数

    // 日志记录与耗时记录的具体实现
    public MiniApplicationContext() {
        this(new TraceSink() {
            private final Logger log = Logger.getLogger(MiniApplicationContext.class.getName());

            @Override
            public void record(String event) {
                log.info(event);
            }

            @Override
            public void recordElapsedNanos(long nanos) {
                log.info("elapsedNanos=" + nanos);
            }
        });
    }

    // 创建DefaultBeanFactory，让这个工厂同时有registry和proxy能力
    public MiniApplicationContext(TraceSink sink) {
        this((BeanDefinitionRegistry registry) -> new DefaultBeanFactory(registry,
                new ProxyFactory(Objects.requireNonNull(sink))));
    } // B的工厂拥有A C的能力

    // 完成工厂初始化，真正注入AOP和beandefinition
    MiniApplicationContext(Function<BeanDefinitionRegistry, ManagedBeanFactory> factoryBuilder) {
        raw = Objects.requireNonNull(factoryBuilder.apply(registry));// 真正执行lamda，获得2的factory，这里不要求是default工厂也可以是测试工厂

        // metric内部直接用一个匿名内部类做统计，装饰器模式
        metrics = new MetricsBeanFactory(new BeanFactory() {
            @Override
            // 返回实际bean对象
            public Object getBean(String name) {
                require(State.RUNNING, "getBean");// running、状态
                if (name == null || name.isBlank())
                    throw new IllegalArgumentException("Invalid name");
                return raw.getBean(name);// 让真正的工厂去创建bean对象
            }

            // 直接返回具体的对象不用类型转换
            @Override
            public <T> T getBean(Class<T> type) {
                require(State.RUNNING, "getBean");
                if (type == null)
                    throw new IllegalArgumentException("Invalid type");
                return raw.getBean(type);
            }
        });
    }

    // 必须和流程图对应操作一致
    private void require(State expected, String operation) {
        if (state != expected)
            throw new ContextStateException(operation + " is invalid in " + state);
    }

    // 显式注册bean
    public void register(String name, Class<?> implementation, ScopeType scope) {
        require(State.NEW, "register");
        registry.register(new BeanDefinition(name, implementation, scope));
    }

    // 自动扫描注册
    public void scan(String basePackage) {
        require(State.NEW, "scan");
        ComponentScanner.scan(basePackage, registry);
    } // 扫描组件

    // 修改容器为运行，不创建bean
    public void start() {
        require(State.NEW, "start");
        state = State.RUNNING;
    }

    // 创建和获取bean，根据name，返回类对象需要强制类型转换
    public Object getBean(String name) {
        return metrics.getBean(name);
    }

    // 根据type获取，直接可以知道类对象类型，不需要转换
    public <T> T getBean(Class<T> type) {
        return metrics.getBean(type);
    }

    // 获取访问统计
    public BeanAccessStats getBeanAccessStats() {
        return metrics.getBeanAccessStats();
    }

    // 关闭容器、bean创建工厂关闭，清空bean注册中心
    @Override
    public void close() {
        if (state == State.CLOSED)
            return;
        state = State.CLOSED;
        try {
            raw.close();
        } finally {
            registry.clear();
        }
    }
}
