package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;
import edu.minispring.core.DuplicateBeanException;
import edu.minispring.core.NoSuchBeanException;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BeanDefinitionRegistry {
    private final Map<String, BeanDefinition> entries = new LinkedHashMap<>();

    public void register(BeanDefinition definition) {
        if (definition == null) throw new IllegalArgumentException("Null definition");
        registerAll(List.of(definition));
    }

    public void registerAll(List<BeanDefinition> definitions) {
        if (definitions == null) throw new IllegalArgumentException("Null definitions");
        Map<String, BeanDefinition> staged = new LinkedHashMap<>();
        for (BeanDefinition definition : definitions) {
            validate(definition);
            String name = definition.name();
            if (entries.containsKey(name) || staged.putIfAbsent(name, definition) != null) {
                throw new DuplicateBeanException("Duplicate bean: " + name);
            }
        }
        entries.putAll(staged);
    }

    private void validate(BeanDefinition definition) {
        if (definition == null || definition.name() == null || definition.name().isBlank()
                || definition.implementation() == null || definition.scope() == null) {
            throw new IllegalArgumentException("Invalid bean definition");
        }
        Class<?> type = definition.implementation();
        if (type.isInterface() || type.isAnnotation() || type.isEnum() || type.isPrimitive()
                || type.isArray() || Modifier.isAbstract(type.getModifiers())) {
            throw new BeanCreationException("Not a concrete class: " + type);
        }
    }

    public BeanDefinition findByName(String name) {
        BeanDefinition definition = entries.get(name);
        if (definition == null) throw new NoSuchBeanException("No bean: " + name);
        return definition;
    }

    public List<BeanDefinition> findByType(Class<?> type) {
        return entries.values().stream().filter(d -> type.isAssignableFrom(d.implementation())).toList();
    }

    public List<BeanDefinition> definitions() {
        return List.copyOf(entries.values());
    }

    public void clear() {
        entries.clear();
    }
}
