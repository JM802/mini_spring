package edu.minispring.core.internal;

import edu.minispring.core.BeanFactory;
import edu.minispring.core.ScopeType;
import edu.minispring.core.TraceSink;

import java.util.List;
import java.util.function.Consumer;

public final class UnmeteredFactoryFixture {
    private UnmeteredFactoryFixture() {}

    public record Registration(String name, Class<?> implementation, ScopeType scope) {}

    public static void withFactory(List<Registration> beans, TraceSink trace, Consumer<BeanFactory> test) {
        // 内部类型留在同包测试夹具里，调用侧仍使用 BeanFactory 的公开查询操作。
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        for (Registration bean : beans) {
            registry.register(new BeanDefinition(bean.name(), bean.implementation(), bean.scope()));
        }
        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new ProxyFactory(trace))) {
            test.accept(factory);
        }
    }
}
