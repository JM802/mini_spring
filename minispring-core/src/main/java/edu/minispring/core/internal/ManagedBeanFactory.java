package edu.minispring.core.internal;

import edu.minispring.core.BeanFactory;

public interface ManagedBeanFactory extends BeanFactory, AutoCloseable {
    void close();

}
