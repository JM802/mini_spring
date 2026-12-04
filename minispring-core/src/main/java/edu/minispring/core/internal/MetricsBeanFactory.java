package edu.minispring.core.internal;

import edu.minispring.core.*;

public class MetricsBeanFactory implements BeanFactory {
    private final BeanFactory delegate;
    public MetricsBeanFactory(BeanFactory delegate) {
        this.delegate = delegate;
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

}
