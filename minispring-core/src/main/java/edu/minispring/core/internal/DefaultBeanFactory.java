package edu.minispring.core.internal;

public class DefaultBeanFactory implements ManagedBeanFactory {
    private final BeanDefinitionRegistry registry;
    private final BeanEnhancer enhancer;
    public DefaultBeanFactory(BeanDefinitionRegistry registry, BeanEnhancer enhancer) {
        this.registry = registry;
        this.enhancer = enhancer;
    }

    public Object getBean(String name) {
        throw new UnsupportedOperationException();
    }

    public <T> T getBean(Class<T> type) {
        throw new UnsupportedOperationException();
    }

    public void close() {
        throw new UnsupportedOperationException();
    }

}
