package edu.minispring.core.internal;

import edu.minispring.core.TraceSink;

public class ProxyFactory implements BeanEnhancer {
    private final TraceSink sink;
    public ProxyFactory(TraceSink sink) {
        this.sink = sink;
    }

    public Object enhance(String name, Object target) {
        throw new UnsupportedOperationException();
    }

}
