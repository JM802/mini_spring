package edu.minispring.core.internal;

import edu.minispring.core.ScopeType;

public record BeanDefinition(String name, Class<?> implementation, ScopeType scope) {}
