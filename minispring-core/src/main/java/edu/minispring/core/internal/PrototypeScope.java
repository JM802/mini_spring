package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;

import java.util.function.Supplier;

/**
 * Scope strategy creating a fresh instance on every lookup without caching.
 */
public class PrototypeScope implements Scope {
    @Override
    public Object get(String name, Supplier<Object> creator) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean name must not be null or blank");
        }
        if (creator == null) {
            throw new IllegalArgumentException("Bean creator must not be null");
        }
        Object instance = creator.get();
        if (instance == null) {
            throw new BeanCreationException("Prototype creator returned null for bean '" + name + "'");
        }
        return instance;
    }

    @Override
    public void clear() {
        // Prototype instances are not tracked or cached by the container.
    }
}
