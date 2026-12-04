package edu.minispring.core.internal;

import java.util.List;

public class BeanDefinitionRegistry {
    public void register(BeanDefinition definition) {
        throw new UnsupportedOperationException();
    }

    public void registerAll(List<BeanDefinition> definitions) {
        throw new UnsupportedOperationException();
    }

    public BeanDefinition findByName(String name) {
        throw new UnsupportedOperationException();
    }

    public List<BeanDefinition> findByType(Class<?> type) {
        throw new UnsupportedOperationException();
    }

    public List<BeanDefinition> definitions() {
        throw new UnsupportedOperationException();
    }

}
