package edu.minispring.core;

import edu.minispring.core.internal.BeanDefinition;
import edu.minispring.core.internal.BeanDefinitionRegistry;
import edu.minispring.core.internal.ManagedBeanFactory;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniApplicationContextTest {
    interface Service {}

    static class Impl implements Service {
        static int count;

        Impl() {
            count++;
        }
    }

    static abstract class AbstractBean {}

    static class Fake implements ManagedBeanFactory {
        final BeanDefinitionRegistry registry;
        Object result;
        RuntimeException failure;
        String name;
        Class<?> type;
        int calls;
        int closes;
        boolean recursive;
        Supplier<Object> supplier;
        Runnable onClose = () -> {};

        Fake(BeanDefinitionRegistry registry) {
            this.registry = registry;
        }

        @Override
        public Object getBean(String name) {
            calls++;
            this.name = name;
            if (failure != null) {
                throw failure;
            }
            if (recursive && name.equals("service")) {
                getBean("dependency");
            }
            return supplier == null ? result : supplier.get();
        }

        @Override
        public <T> T getBean(Class<T> type) {
            calls++;
            this.type = type;
            if (failure != null) {
                throw failure;
            }
            return type.cast(result);
        }

        @Override
        public void close() {
            closes++;
            onClose.run();
        }
    }

    private Fake fake;

    private MiniApplicationContext context() {
        return new MiniApplicationContext((BeanDefinitionRegistry registry) -> fake = new Fake(registry));
    }

    @Test
    void T01_T12_delegationAndSnapshots() {
        var context = context();
        var value = new Impl();
        fake.result = value;
        context.register("service", Impl.class, ScopeType.SINGLETON);
        context.start();
        assertSame(value, context.getBean("service"));
        assertEquals("service", fake.name);
        assertSame(value, context.getBean(Service.class));
        assertSame(Service.class, fake.type);
        assertEquals(2, fake.calls);
        var old = context.getBeanAccessStats();
        assertEquals(new BeanAccessStats(2, 2, 0), old);
        var error = new NoSuchBeanException("missing");
        fake.failure = error;
        assertSame(error, assertThrows(NoSuchBeanException.class, () -> context.getBean("missing")));
        assertEquals(new BeanAccessStats(3, 2, 1), context.getBeanAccessStats());
        assertEquals(new BeanAccessStats(2, 2, 0), old);
        context.close();
    }

    @Test
    void T13_internalRecursiveCallCountsOnlyExternalRequest() {
        var context = context();
        fake.result = new Impl();
        fake.recursive = true;
        context.start();
        assertSame(fake.result, context.getBean("service"));
        assertEquals(2, fake.calls);
        assertEquals(new BeanAccessStats(1, 1, 0), context.getBeanAccessStats());
        context.close();
    }

    @Test
    void X01_duplicateRetainsOriginal() {
        var context = context();
        context.register("a", Impl.class, ScopeType.SINGLETON);
        var before = fake.registry.definitions();
        assertThrows(DuplicateBeanException.class, () -> context.register("a", String.class, ScopeType.PROTOTYPE));
        assertEquals(before, fake.registry.definitions());
        context.close();
    }

    @Test
    void X02_closedGetCountsFailure() {
        var context = context();
        context.start();
        context.close();
        assertThrows(ContextStateException.class, () -> context.getBean("x"));
        assertEquals(new BeanAccessStats(1, 0, 1), context.getBeanAccessStats());
    }

    @Test
    void X07_stateBeforeArgumentsAndLazyCreation() {
        Impl.count = 0;
        var context = context();
        context.register("s", Impl.class, ScopeType.SINGLETON);
        assertThrows(ContextStateException.class, () -> context.getBean((String) null));
        assertThrows(ContextStateException.class, () -> context.getBean((Class<?>) null));
        assertEquals(0, fake.calls);
        assertEquals(new BeanAccessStats(2, 0, 2), context.getBeanAccessStats());
        assertEquals(0, Impl.count);
        context.start();
        assertEquals(0, Impl.count);
        assertThrows(ContextStateException.class, () -> context.register(null, null, null));
        assertThrows(ContextStateException.class, () -> context.scan("edu..bad"));
        assertThrows(ContextStateException.class, context::start);
        assertEquals(new BeanAccessStats(2, 0, 2), context.getBeanAccessStats());
        fake.supplier = Impl::new;
        assertInstanceOf(Impl.class, context.getBean("s"));
        assertEquals(1, Impl.count);
        context.close();
    }

    @Test
    void X16_invalidArgumentsAndEmptyScan() {
        var context = context();
        context.register("s", Impl.class, ScopeType.SINGLETON);
        var before = fake.registry.definitions();
        var stats = context.getBeanAccessStats();
        assertThrows(IllegalArgumentException.class, () -> context.scan("edu..bad"));
        context.scan("edu.minispring.no_such_package");
        assertEquals(before, fake.registry.definitions());
        assertEquals(stats, context.getBeanAccessStats());
        context.start();
        assertThrows(IllegalArgumentException.class, () -> context.getBean((String) null));
        assertThrows(IllegalArgumentException.class, () -> context.getBean("  "));
        assertThrows(IllegalArgumentException.class, () -> context.getBean((Class<?>) null));
        assertEquals(new BeanAccessStats(3, 0, 3), context.getBeanAccessStats());
        assertEquals(0, fake.calls);
        context.close();
        assertThrows(ContextStateException.class, () -> context.getBean((String) null));
        assertThrows(ContextStateException.class, () -> context.scan("edu..bad"));
    }

    @Test
    void closeFailureStillClosesAndClears() {
        var context = context();
        context.register("s", Impl.class, ScopeType.SINGLETON);
        context.start();
        var error = new IllegalStateException("close");
        fake.onClose = () -> {
            assertThrows(ContextStateException.class, () -> context.getBean("s"));
            throw error;
        };
        assertSame(error, assertThrows(IllegalStateException.class, context::close));
        assertTrue(fake.registry.definitions().isEmpty());
        context.close();
        assertEquals(1, fake.closes);
        assertEquals(new BeanAccessStats(1, 0, 1), context.getBeanAccessStats());
    }

    @Test
    void registrySnapshotsOrderingAndValidation() {
        var registry = new BeanDefinitionRegistry();
        var first = new BeanDefinition(" a ", Impl.class, ScopeType.SINGLETON);
        var second = new BeanDefinition("b", Impl.class, ScopeType.PROTOTYPE);
        registry.register(first);
        var old = registry.definitions();
        var oldType = registry.findByType(Service.class);
        registry.register(second);
        assertSame(first, registry.findByName(" a "));
        assertThrows(NoSuchBeanException.class, () -> registry.findByName("a"));
        assertEquals(List.of(first, second), registry.findByType(Service.class));
        assertEquals(List.of(first), old);
        assertEquals(List.of(first), oldType);
        assertThrows(UnsupportedOperationException.class, () -> old.add(second));
        assertThrows(UnsupportedOperationException.class, () -> registry.findByType(Service.class).clear());
        assertThrows(IllegalArgumentException.class, () -> registry.register(new BeanDefinition(" ", Impl.class, ScopeType.SINGLETON)));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new BeanDefinition("x", null, ScopeType.SINGLETON)));
        assertThrows(BeanCreationException.class, () -> registry.register(new BeanDefinition("x", Service.class, ScopeType.SINGLETON)));
        assertThrows(BeanCreationException.class, () -> registry.register(new BeanDefinition("x", AbstractBean.class, ScopeType.SINGLETON)));
        assertThrows(DuplicateBeanException.class, () -> registry.registerAll(List.of(new BeanDefinition("new", String.class, ScopeType.SINGLETON), second)));
        assertEquals(List.of(first, second), registry.definitions());
    }
}
