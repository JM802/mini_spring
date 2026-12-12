package edu.minispring.core;

import edu.minispring.core.internal.BeanDefinition;
import edu.minispring.core.internal.BeanDefinitionRegistry;
import edu.minispring.core.internal.ManagedBeanFactory;
import edu.minispring.core.scanfixture.discovery.Probe;
import edu.minispring.core.scanfixture.discovery.URLService;
import edu.minispring.core.scanfixture.discovery.sub.Child;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ComponentScannerTest {
    private BeanDefinitionRegistry registry;

    private MiniApplicationContext context() {
        return new MiniApplicationContext((BeanDefinitionRegistry definitions) -> {
            registry = definitions;
            return new ManagedBeanFactory() {
                @Override
                public Object getBean(String name) {
                    return null;
                }

                @Override
                public <T> T getBean(Class<T> type) {
                    return null;
                }

                @Override
                public void close() {}
            };
        });
    }

    @Test
    void S01_discoveryIsSortedAndDoesNotInitialize() {
        var context = context();
        assertEquals(0, Probe.initialized);
        assertEquals(0, Probe.constructed);
        context.scan("edu.minispring.core.scanfixture.discovery");
        assertEquals(List.of(
                new BeanDefinition("uRLService", URLService.class, ScopeType.SINGLETON),
                new BeanDefinition("child", Child.class, ScopeType.SINGLETON)), registry.definitions());
        assertEquals(0, Probe.initialized);
        assertEquals(0, Probe.constructed);
        context.close();
    }

    @Test
    void scanSkipsComponentWithoutPublicConstructor() {
        try (var context = new MiniApplicationContext(event -> {})) {
            context.scan("edu.minispring.core.scanfixture.discovery");
            context.start();

            assertThrows(NoSuchBeanException.class, () -> context.getBean("privateConstructorComponent"));
            assertInstanceOf(Child.class, context.getBean("child"));
        }
    }

    @Test
    void S03_existingConflictIsAtomic() {
        var context = context();
        context.register("zulu", String.class, ScopeType.PROTOTYPE);
        var before = registry.definitions();
        assertThrows(DuplicateBeanException.class, () -> context.scan("edu.minispring.core.scanfixture.conflict"));
        assertEquals(before, registry.definitions());
        context.close();
    }

    @Test
    void S03_batchConflictIsAtomic() {
        var context = context();
        context.register("existing", String.class, ScopeType.SINGLETON);
        var before = registry.definitions();
        assertThrows(DuplicateBeanException.class, () -> context.scan("edu.minispring.core.scanfixture.batch"));
        assertEquals(before, registry.definitions());
        context.close();
    }

    @Test
    void X11_annotationContracts() throws Exception {
        for (var annotation : List.of(Component.class, Qualifier.class, Init.class, Destroy.class, Monitored.class)) {
            assertEquals(RetentionPolicy.RUNTIME, annotation.getAnnotation(Retention.class).value());
            var expected = annotation == Component.class ? ElementType.TYPE
                    : annotation == Qualifier.class ? ElementType.PARAMETER : ElementType.METHOD;
            assertArrayEquals(new ElementType[] {expected}, annotation.getAnnotation(Target.class).value());
            assertEquals(annotation == Qualifier.class ? 1 : 0, annotation.getDeclaredMethods().length);
        }
        assertEquals(String.class, Qualifier.class.getDeclaredMethod("value").getReturnType());
    }
}
