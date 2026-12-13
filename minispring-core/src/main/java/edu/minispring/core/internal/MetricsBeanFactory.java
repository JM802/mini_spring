package edu.minispring.core.internal;

import edu.minispring.core.BeanAccessStats;
import edu.minispring.core.BeanFactory;

public class MetricsBeanFactory implements BeanFactory {
    private final BeanFactory delegate;
    private long success;
    private long failure;

    public MetricsBeanFactory(BeanFactory delegate) {
        this.delegate = delegate;
    }

    @Override
    public Object getBean(String name) {
        boolean succeeded = false;
        try {
            Object value = delegate.getBean(name);
            succeeded = true;
            return value;
        } finally {
            record(succeeded);
        }
    }

    @Override
    public <T> T getBean(Class<T> type) {
        boolean succeeded = false;
        try {
            T value = delegate.getBean(type);
            succeeded = true;
            return value;
        } finally {
            record(succeeded);
        }
    }

    private void record(boolean succeeded) {
        if (succeeded) success++;
        else failure++;
    }

    public BeanAccessStats getBeanAccessStats() {
        return new BeanAccessStats(success + failure, success, failure);
    }
}
