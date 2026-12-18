package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Scope strategy caching each successfully created and enhanced singleton
 * instance by bean name.
 */
public class SingletonScope implements Scope {
    private final Map<String, Object> cache = new LinkedHashMap<>();
    // 缓存对象

    @Override
    public Object get(String name, Supplier<Object> creator) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean name must not be null or blank");
        }
        if (creator == null) {
            throw new IllegalArgumentException("Bean creator must not be null");
        }
        if (cache.containsKey(name)) {
            return cache.get(name);// 存在直接返回对象
        }
        // Avoid Map.computeIfAbsent because recursive singleton creation mutates the
        // same map.
        Object instance = creator.get();
        if (instance == null) {
            throw new BeanCreationException("Singleton creator returned null for bean '" + name + "'");
        }
        cache.put(name, instance);
        return instance;
    }

    @Override
    public void clear() {
        cache.clear();
    }
}
