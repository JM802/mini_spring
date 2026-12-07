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

public final class MiniApplicationContext implements AutoCloseable {
    private enum State { NEW, RUNNING, CLOSED }

    private State state = State.NEW;
    private final BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
    private final ManagedBeanFactory raw;
    private final MetricsBeanFactory metrics;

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

    public MiniApplicationContext(TraceSink sink) {
        this((BeanDefinitionRegistry registry) -> new DefaultBeanFactory(registry, new ProxyFactory(Objects.requireNonNull(sink))));
    }

    MiniApplicationContext(Function<BeanDefinitionRegistry, ManagedBeanFactory> factoryBuilder) {
        raw = Objects.requireNonNull(factoryBuilder.apply(registry));
        metrics = new MetricsBeanFactory(new BeanFactory() {
            @Override
            public Object getBean(String name) {
                require(State.RUNNING, "getBean");
                if (name == null || name.isBlank()) throw new IllegalArgumentException("Invalid name");
                return raw.getBean(name);
            }

            @Override
            public <T> T getBean(Class<T> type) {
                require(State.RUNNING, "getBean");
                if (type == null) throw new IllegalArgumentException("Invalid type");
                return raw.getBean(type);
            }
        });
    }

    private void require(State expected, String operation) {
        if (state != expected) throw new ContextStateException(operation + " is invalid in " + state);
    }

    public void register(String name, Class<?> implementation, ScopeType scope) {
        require(State.NEW, "register");
        registry.register(new BeanDefinition(name, implementation, scope));
    }

    public void scan(String basePackage) {
        require(State.NEW, "scan");
        ComponentScanner.scan(basePackage, registry);
    }

    public void start() {
        require(State.NEW, "start");
        state = State.RUNNING;
    }

    public Object getBean(String name) {
        return metrics.getBean(name);
    }

    public <T> T getBean(Class<T> type) {
        return metrics.getBean(type);
    }

    public BeanAccessStats getBeanAccessStats() {
        return metrics.getBeanAccessStats();
    }

    @Override
    public void close() {
        if (state == State.CLOSED) return;
        state = State.CLOSED;
        try {
            raw.close();
        } finally {
            registry.clear();
        }
    }
}
