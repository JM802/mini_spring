package edu.minispring.core.internal;

import java.util.function.Supplier;

public interface Scope {
    Object get(String name, Supplier<Object> creator);
    void clear();

}
