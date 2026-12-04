package edu.minispring.core;

import edu.minispring.core.internal.*;
import java.util.function.Function;

public final class MiniApplicationContext implements AutoCloseable {
    private final TraceSink traceSink;
    private final Function<BeanDefinitionRegistry, ManagedBeanFactory> factoryBuilder;
    public MiniApplicationContext() {
        this.traceSink = null;
        this.factoryBuilder = null;
    }

    public MiniApplicationContext(TraceSink traceSink) {
        this.traceSink = traceSink;
        this.factoryBuilder = null;
    }
    MiniApplicationContext(Function<BeanDefinitionRegistry, ManagedBeanFactory> factoryBuilder) {
        this.traceSink = null;
        this.factoryBuilder = factoryBuilder;
    }

    public void register(String name, Class<?> implementation, ScopeType scope) {
        throw new UnsupportedOperationException();
    }

    public void scan(String basePackage) {
        throw new UnsupportedOperationException();
    }

    public void start() {
        throw new UnsupportedOperationException();
    }

    public Object getBean(String name) {
        throw new UnsupportedOperationException();
    }

    public <T> T getBean(Class<T> type) {
        throw new UnsupportedOperationException();
    }

    public BeanAccessStats getBeanAccessStats() {
        throw new UnsupportedOperationException();
    }

    public void close() {
        throw new UnsupportedOperationException();
    }

}
