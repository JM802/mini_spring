package edu.minispring.core.internal;

import java.util.function.Supplier;

public class PrototypeScope implements Scope {
    public Object get(String name, Supplier<Object> creator) {
        throw new UnsupportedOperationException();
    }

    public void clear() {
        throw new UnsupportedOperationException();
    }

}
