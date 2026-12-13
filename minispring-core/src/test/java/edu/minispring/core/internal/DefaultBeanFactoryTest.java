package edu.minispring.core.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.minispring.core.AmbiguousBeanException;
import edu.minispring.core.BeanCreationException;
import edu.minispring.core.BeanDestructionException;
import edu.minispring.core.BeanTypeException;
import edu.minispring.core.CircularDependencyException;
import edu.minispring.core.Destroy;
import edu.minispring.core.Init;
import edu.minispring.core.NoSuchBeanException;
import edu.minispring.core.Qualifier;
import edu.minispring.core.ScopeType;

class DefaultBeanFactoryTest {

    @Test
    @DisplayName("T02 两次获取 singleton 返回同一引用，构造、初始化与增强各执行一次")
    void singletonReusesSameReferenceAndInitializesOnce() {
        List<String> events = new ArrayList<>();
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("tracked", TrackedSingleton.class, ScopeType.SINGLETON);
        RecordingBeanEnhancer enhancer = new RecordingBeanEnhancer((name, target) -> {
            events.add("enhance:" + name);
            return target;
        });

        TrackedSingleton.reset(events);
        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, enhancer)) {
            TrackedSingleton first = factory.getBean(TrackedSingleton.class);
            TrackedSingleton second = (TrackedSingleton) factory.getBean("tracked");

            assertSame(first, second);
            assertEquals(1, TrackedSingleton.constructCount.get());
            assertEquals(1, TrackedSingleton.initCount.get());
            assertEquals(1, enhancer.callCount());
            assertEquals(List.of("construct", "init", "enhance:tracked"), events);
        }
    }

    @Test
    @DisplayName("T03 两次获取 prototype 返回不同引用并各自初始化一次")
    void prototypeCreatesAndInitializesFreshInstanceEachTime() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("proto", TrackedPrototype.class, ScopeType.PROTOTYPE);
        TrackedPrototype.reset();

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            TrackedPrototype first = (TrackedPrototype) factory.getBean("proto");
            TrackedPrototype second = factory.getBean(TrackedPrototype.class);

            assertNotSame(first, second);
            assertEquals(2, TrackedPrototype.constructCount.get());
            assertEquals(2, TrackedPrototype.initCount.get());
            assertEquals(1, first.initCalls());
            assertEquals(1, second.initCalls());
        }
    }

    @Test
    @DisplayName("T04 构造器注入复用 singleton 依赖，并在 singleton 装配时固定 prototype 依赖")
    void injectsSingletonAndFixesPrototypeInsideSingleton() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("depSingleton", TrackedSingleton.class, ScopeType.SINGLETON)
                .add("holderA", SingletonConsumer.class, ScopeType.SINGLETON)
                .add("protoDep", TrackedPrototype.class, ScopeType.PROTOTYPE)
                .add("protoHolder", PrototypeInSingletonHolder.class, ScopeType.SINGLETON);
        TrackedSingleton.reset(new ArrayList<>());
        TrackedPrototype.reset();

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            SingletonConsumer consumer = factory.getBean(SingletonConsumer.class);
            TrackedSingleton directSingleton = factory.getBean(TrackedSingleton.class);
            assertSame(directSingleton, consumer.dependency());

            PrototypeInSingletonHolder holder = factory.getBean(PrototypeInSingletonHolder.class);
            TrackedPrototype heldFirst = holder.prototype();
            TrackedPrototype heldSecond = holder.prototype();
            TrackedPrototype directProto = factory.getBean(TrackedPrototype.class);

            assertSame(heldFirst, heldSecond);
            assertNotSame(heldFirst, directProto);
        }
    }

    @Test
    @DisplayName("T05 同接口存在两个候选且无 @Qualifier 时抛 AmbiguousBeanException")
    void throwsAmbiguousBeanExceptionWhenMultipleCandidatesWithoutQualifier() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("first", FirstGreeting.class, ScopeType.SINGLETON)
                .add("second", SecondGreeting.class, ScopeType.SINGLETON)
                .add("consumer", UnqualifiedGreetingConsumer.class, ScopeType.SINGLETON);

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            assertThrows(AmbiguousBeanException.class, () -> factory.getBean(UnqualifiedGreetingConsumer.class));
        }
    }

    @Test
    @DisplayName("T06 @Qualifier 按名称选择成功，名称不存在或类型不兼容分别报错")
    void qualifierSelectsTargetOrFailsOnMissingNameOrTypeMismatch() {
        StubBeanDefinitionRegistry successRegistry = new StubBeanDefinitionRegistry()
                .add("first", FirstGreeting.class, ScopeType.SINGLETON)
                .add("second", SecondGreeting.class, ScopeType.SINGLETON)
                .add("consumer", QualifiedSecondGreetingConsumer.class, ScopeType.SINGLETON);
        try (DefaultBeanFactory factory = new DefaultBeanFactory(successRegistry, new RecordingBeanEnhancer())) {
            QualifiedSecondGreetingConsumer consumer = factory.getBean(QualifiedSecondGreetingConsumer.class);
            assertEquals("second", consumer.greeting().message());
        }

        StubBeanDefinitionRegistry missingRegistry = new StubBeanDefinitionRegistry()
                .add("consumer", MissingQualifierConsumer.class, ScopeType.SINGLETON);
        try (DefaultBeanFactory factory = new DefaultBeanFactory(missingRegistry, new RecordingBeanEnhancer())) {
            assertThrows(NoSuchBeanException.class, () -> factory.getBean(MissingQualifierConsumer.class));
        }

        StubBeanDefinitionRegistry mismatchRegistry = new StubBeanDefinitionRegistry()
                .add("wrongBean", UnrelatedBean.class, ScopeType.SINGLETON)
                .add("consumer", TypeMismatchQualifierConsumer.class, ScopeType.SINGLETON);
        try (DefaultBeanFactory factory = new DefaultBeanFactory(mismatchRegistry, new RecordingBeanEnhancer())) {
            assertThrows(BeanTypeException.class, () -> factory.getBean(TypeMismatchQualifierConsumer.class));
        }
    }

    @Test
    @DisplayName("T07 连续两次触发 A→B→A 均报告完整路径且复位创建标记")
    void detectsCircularDependencyTwiceAndRecoversForUnrelatedBean() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("A", CycleA.class, ScopeType.SINGLETON)
                .add("B", CycleB.class, ScopeType.SINGLETON)
                .add("unrelated", UnrelatedBean.class, ScopeType.SINGLETON);

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            CircularDependencyException first =
                    assertThrows(CircularDependencyException.class, () -> factory.getBean("A"));
            CircularDependencyException second =
                    assertThrows(CircularDependencyException.class, () -> factory.getBean("A"));

            assertTrue(first.getMessage().contains("A\u2192B\u2192A"), first.getMessage());
            assertTrue(second.getMessage().contains("A\u2192B\u2192A"), second.getMessage());

            UnrelatedBean unrelated = factory.getBean(UnrelatedBean.class);
            assertEquals("ok", unrelated.status());
        }
    }

    @Test
    @DisplayName("T08 依赖先初始化，close 时按逆序销毁原始目标且重复 close 不重复销毁")
    void initializesInDependencyOrderAndDestroysRawTargetsInReverseOnce() {
        List<String> events = new ArrayList<>();
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("leaf", OrderedLeaf.class, ScopeType.SINGLETON)
                .add("root", OrderedRoot.class, ScopeType.SINGLETON);
        RecordingBeanEnhancer wrappingEnhancer = new RecordingBeanEnhancer((name, target) -> {
            if ("leaf".equals(name)) {
                return (OrderedLeafContract) () -> "wrapped-leaf";
            }
            return target;
        });

        OrderedLeaf.events = events;
        OrderedRoot.events = events;

        DefaultBeanFactory factory = new DefaultBeanFactory(registry, wrappingEnhancer);
        OrderedRoot root = factory.getBean(OrderedRoot.class);
        assertEquals("wrapped-leaf", root.leaf().label());
        assertEquals(List.of("init:leaf", "init:root"), events);

        factory.close();
        assertEquals(List.of("init:leaf", "init:root", "destroy:root", "destroy:leaf"), events);

        factory.close();
        assertEquals(List.of("init:leaf", "init:root", "destroy:root", "destroy:leaf"), events);
    }

    @Test
    @DisplayName("X03 获取未注册类型抛 NoSuchBeanException 且构造计数保持零")
    void throwsNoSuchBeanExceptionForUnregisteredTypeWithoutConstructing() {
        AtomicInteger anyConstructs = new AtomicInteger();
        CountedFallback.constructs = anyConstructs;
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("other", CountedFallback.class, ScopeType.SINGLETON);

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            assertThrows(NoSuchBeanException.class, () -> factory.getBean(Greeting.class));
            assertEquals(0, anyConstructs.get());
        }
    }

    @Test
    @DisplayName("X04 存在多个 public 构造器时抛 BeanCreationException 且构造计数保持零")
    void rejectsMultiplePublicConstructorsBeforeConstruction() {
        MultipleConstructorsBean.constructCount.set(0);
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("multiCtor", MultipleConstructorsBean.class, ScopeType.SINGLETON);

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            assertThrows(BeanCreationException.class, () -> factory.getBean("multiCtor"));
            assertEquals(0, MultipleConstructorsBean.constructCount.get());
        }
    }

    @Test
    @DisplayName("X06 某单例销毁失败后其余单例仍按逆序销毁并抛出 BeanDestructionException，再次关闭不重复销毁")
    void continuesReverseDestructionWhenOneDestroyFailsAndThrowsAggregatedException() {
        List<String> destroyOrder = new ArrayList<>();
        DestroyStepA.destroyOrder = destroyOrder;
        FailingDestroyStepB.destroyOrder = destroyOrder;
        DestroyStepC.destroyOrder = destroyOrder;

        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("stepA", DestroyStepA.class, ScopeType.SINGLETON)
                .add("stepB", FailingDestroyStepB.class, ScopeType.SINGLETON)
                .add("stepC", DestroyStepC.class, ScopeType.SINGLETON);

        DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer());
        factory.getBean(DestroyStepC.class);

        assertThrows(BeanDestructionException.class, factory::close);
        assertEquals(List.of("destroy:C", "destroy:B", "destroy:A"), destroyOrder);

        factory.close();
        assertEquals(List.of("destroy:C", "destroy:B", "destroy:A"), destroyOrder);
    }

    @Test
    @DisplayName("X08 构造器或 @Init 首次失败不缓存失败实例，第二次获取重新构造并成功")
    void retriesSingletonCreationAfterConstructorOrInitFailure() {
        FlakyConstructorBean.reset();
        FlakyInitBean.reset();
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("flakyCtor", FlakyConstructorBean.class, ScopeType.SINGLETON)
                .add("flakyInit", FlakyInitBean.class, ScopeType.SINGLETON);

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            assertThrows(BeanCreationException.class, () -> factory.getBean("flakyCtor"));
            FlakyConstructorBean recoveredCtor = factory.getBean(FlakyConstructorBean.class);
            assertSame(recoveredCtor, factory.getBean("flakyCtor"));
            assertEquals(2, FlakyConstructorBean.constructCount.get());

            assertThrows(BeanCreationException.class, () -> factory.getBean("flakyInit"));
            FlakyInitBean recoveredInit = factory.getBean(FlakyInitBean.class);
            assertSame(recoveredInit, factory.getBean("flakyInit"));
            assertEquals(2, FlakyInitBean.constructCount.get());
            assertEquals(2, FlakyInitBean.initCount.get());
        }
    }

    @Test
    @DisplayName("X09 两个独立工厂的同名 singleton 引用不同，关闭工厂不销毁 prototype")
    void isolatesSingletonsPerFactoryAndDoesNotDestroyPrototypes() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("singleton", UnrelatedBean.class, ScopeType.SINGLETON)
                .add("proto", PrototypeWithDestroy.class, ScopeType.PROTOTYPE);
        PrototypeWithDestroy.destroyCount.set(0);

        DefaultBeanFactory firstFactory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer());
        DefaultBeanFactory secondFactory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer());

        UnrelatedBean firstSingleton = (UnrelatedBean) firstFactory.getBean("singleton");
        UnrelatedBean secondSingleton = (UnrelatedBean) secondFactory.getBean("singleton");
        assertNotSame(firstSingleton, secondSingleton);

        firstFactory.getBean("proto");
        firstFactory.close();
        secondFactory.close();

        assertEquals(0, PrototypeWithDestroy.destroyCount.get());
    }

    @Test
    @DisplayName("X13 拒绝非法或重复的 @Init/@Destroy 回调且构造前失败，合法单回调各执行一次")
    void validatesLifecycleAnnotationsBeforeConstructionAndExecutesValidPairOnce() {
        List<Class<?>> invalidTypes = List.of(
                TwoInitBean.class,
                TwoDestroyBean.class,
                ParameterizedInitBean.class,
                NonVoidDestroyBean.class,
                StaticInitBean.class,
                PrivateDestroyBean.class
        );

        for (Class<?> invalidType : invalidTypes) {
            InvalidCallbackProbe.reset();
            StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                    .add("invalid", invalidType, ScopeType.SINGLETON);
            try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
                assertThrows(BeanCreationException.class, () -> factory.getBean("invalid"), invalidType.getSimpleName());
                assertEquals(0, InvalidCallbackProbe.constructCount.get(), invalidType.getSimpleName());
                assertEquals(0, InvalidCallbackProbe.callbackCount.get(), invalidType.getSimpleName());
            }
        }

        ValidLifecycleBean.reset();
        StubBeanDefinitionRegistry validRegistry = new StubBeanDefinitionRegistry()
                .add("valid", ValidLifecycleBean.class, ScopeType.SINGLETON);
        DefaultBeanFactory factory = new DefaultBeanFactory(validRegistry, new RecordingBeanEnhancer());
        factory.getBean(ValidLifecycleBean.class);
        assertEquals(1, ValidLifecycleBean.initCount.get());
        assertEquals(0, ValidLifecycleBean.destroyCount.get());

        factory.close();
        assertEquals(1, ValidLifecycleBean.initCount.get());
        assertEquals(1, ValidLifecycleBean.destroyCount.get());
    }

    @Test
    @DisplayName("生命周期回调沿用未覆写的公开方法，覆写时仅检查子类注解")
    void resolvesInheritedAndOverriddenLifecycleCallbacks() {
        StubBeanDefinitionRegistry registry = new StubBeanDefinitionRegistry()
                .add("inherited", InheritedLifecycleBean.class, ScopeType.SINGLETON)
                .add("unannotated", UnannotatedLifecycleOverride.class, ScopeType.SINGLETON)
                .add("annotated", AnnotatedLifecycleOverride.class, ScopeType.SINGLETON);
        InheritedLifecycleBean inherited;
        UnannotatedLifecycleOverride unannotated;
        AnnotatedLifecycleOverride annotated;

        try (DefaultBeanFactory factory = new DefaultBeanFactory(registry, new RecordingBeanEnhancer())) {
            inherited = factory.getBean(InheritedLifecycleBean.class);
            unannotated = factory.getBean(UnannotatedLifecycleOverride.class);
            annotated = factory.getBean(AnnotatedLifecycleOverride.class);

            assertEquals(List.of("base-init"), inherited.callbacks);
            assertTrue(unannotated.callbacks.isEmpty());
            assertEquals(List.of("override-init"), annotated.callbacks);
        }

        assertEquals(List.of("base-init", "base-destroy"), inherited.callbacks);
        assertTrue(unannotated.callbacks.isEmpty());
        assertEquals(List.of("override-init", "override-destroy"), annotated.callbacks);
    }

    public static class LifecycleParent {
        final List<String> callbacks = new ArrayList<>();

        @Init
        public void initialize() {
            callbacks.add("base-init");
        }

        @Destroy
        public void destroy() {
            callbacks.add("base-destroy");
        }
    }

    public static final class InheritedLifecycleBean extends LifecycleParent {
    }

    public static final class UnannotatedLifecycleOverride extends LifecycleParent {
        @Override
        public void initialize() {
            callbacks.add("unexpected-init");
        }

        @Override
        public void destroy() {
            callbacks.add("unexpected-destroy");
        }
    }

    public static final class AnnotatedLifecycleOverride extends LifecycleParent {
        @Override
        @Init
        public void initialize() {
            callbacks.add("override-init");
        }

        @Override
        @Destroy
        public void destroy() {
            callbacks.add("override-destroy");
        }
    }

    private static final class StubBeanDefinitionRegistry extends BeanDefinitionRegistry {
        private final Map<String, BeanDefinition> map = new LinkedHashMap<>();

        StubBeanDefinitionRegistry add(String name, Class<?> implementation, ScopeType scope) {
            map.put(name, new BeanDefinition(name, implementation, scope));
            return this;
        }

        @Override
        public BeanDefinition findByName(String name) {
            BeanDefinition definition = map.get(name);
            if (definition == null) {
                throw new NoSuchBeanException("No bean: " + name);
            }
            return definition;
        }

        @Override
        public List<BeanDefinition> findByType(Class<?> type) {
            return map.values().stream()
                    .filter(definition -> type.isAssignableFrom(definition.implementation()))
                    .toList();
        }

        @Override
        public List<BeanDefinition> definitions() {
            return List.copyOf(map.values());
        }
    }

    private static final class RecordingBeanEnhancer implements BeanEnhancer {
        private final BiFunction<String, Object, Object> transformer;
        private int calls;

        RecordingBeanEnhancer() {
            this((name, target) -> target);
        }

        RecordingBeanEnhancer(BiFunction<String, Object, Object> transformer) {
            this.transformer = transformer;
        }

        @Override
        public Object enhance(String name, Object target) {
            calls++;
            return transformer.apply(name, target);
        }

        int callCount() {
            return calls;
        }
    }

    public static class TrackedSingleton {
        private static final AtomicInteger constructCount = new AtomicInteger();
        private static final AtomicInteger initCount = new AtomicInteger();
        private static List<String> events = new ArrayList<>();

        public TrackedSingleton() {
            constructCount.incrementAndGet();
            events.add("construct");
        }

        @Init
        public void init() {
            initCount.incrementAndGet();
            events.add("init");
        }

        static void reset(List<String> sharedEvents) {
            constructCount.set(0);
            initCount.set(0);
            events = sharedEvents;
        }
    }

    public static class TrackedPrototype {
        private static final AtomicInteger constructCount = new AtomicInteger();
        private static final AtomicInteger initCount = new AtomicInteger();
        private int instanceInitCalls;

        public TrackedPrototype() {
            constructCount.incrementAndGet();
        }

        @Init
        public void init() {
            initCount.incrementAndGet();
            instanceInitCalls++;
        }

        int initCalls() {
            return instanceInitCalls;
        }

        static void reset() {
            constructCount.set(0);
            initCount.set(0);
        }
    }

    public static class SingletonConsumer {
        private final TrackedSingleton dependency;

        public SingletonConsumer(TrackedSingleton dependency) {
            this.dependency = dependency;
        }

        TrackedSingleton dependency() {
            return dependency;
        }
    }

    public static class PrototypeInSingletonHolder {
        private final TrackedPrototype prototype;

        public PrototypeInSingletonHolder(TrackedPrototype prototype) {
            this.prototype = prototype;
        }

        TrackedPrototype prototype() {
            return prototype;
        }
    }

    public interface Greeting {
        String message();
    }

    public static class FirstGreeting implements Greeting {
        public FirstGreeting() {}

        @Override
        public String message() {
            return "first";
        }
    }

    public static class SecondGreeting implements Greeting {
        public SecondGreeting() {}

        @Override
        public String message() {
            return "second";
        }
    }

    public static class UnqualifiedGreetingConsumer {
        public UnqualifiedGreetingConsumer(Greeting greeting) {}
    }

    public static class QualifiedSecondGreetingConsumer {
        private final Greeting greeting;

        public QualifiedSecondGreetingConsumer(@Qualifier("second") Greeting greeting) {
            this.greeting = greeting;
        }

        Greeting greeting() {
            return greeting;
        }
    }

    public static class MissingQualifierConsumer {
        public MissingQualifierConsumer(@Qualifier("doesNotExist") Greeting greeting) {}
    }

    public static class TypeMismatchQualifierConsumer {
        public TypeMismatchQualifierConsumer(@Qualifier("wrongBean") Greeting greeting) {}
    }

    public static class UnrelatedBean {
        public UnrelatedBean() {}

        String status() {
            return "ok";
        }
    }

    public static class CycleA {
        public CycleA(CycleB b) {}
    }

    public static class CycleB {
        public CycleB(CycleA a) {}
    }

    public interface OrderedLeafContract {
        String label();
    }

    public static class OrderedLeaf implements OrderedLeafContract {
        private static List<String> events = new ArrayList<>();

        public OrderedLeaf() {}

        @Override
        public String label() {
            return "raw-leaf";
        }

        @Init
        public void init() {
            events.add("init:leaf");
        }

        @Destroy
        public void destroy() {
            events.add("destroy:leaf");
        }
    }

    public static class OrderedRoot {
        private static List<String> events = new ArrayList<>();
        private final OrderedLeafContract leaf;

        public OrderedRoot(OrderedLeafContract leaf) {
            this.leaf = leaf;
        }

        OrderedLeafContract leaf() {
            return leaf;
        }

        @Init
        public void init() {
            events.add("init:root");
        }

        @Destroy
        public void destroy() {
            events.add("destroy:root");
        }
    }

    public static class CountedFallback {
        private static AtomicInteger constructs = new AtomicInteger();

        public CountedFallback() {
            constructs.incrementAndGet();
        }
    }

    public static class MultipleConstructorsBean {
        private static final AtomicInteger constructCount = new AtomicInteger();

        public MultipleConstructorsBean() {
            constructCount.incrementAndGet();
        }

        public MultipleConstructorsBean(String ignored) {
            constructCount.incrementAndGet();
        }
    }

    public static class DestroyStepA {
        private static List<String> destroyOrder = new ArrayList<>();

        public DestroyStepA() {}

        @Destroy
        public void destroy() {
            destroyOrder.add("destroy:A");
        }
    }

    public static class FailingDestroyStepB {
        private static List<String> destroyOrder = new ArrayList<>();

        public FailingDestroyStepB(DestroyStepA a) {}

        @Destroy
        public void destroy() {
            destroyOrder.add("destroy:B");
            throw new IllegalStateException("destroy failure in B");
        }
    }

    public static class DestroyStepC {
        private static List<String> destroyOrder = new ArrayList<>();

        public DestroyStepC(FailingDestroyStepB b) {}

        @Destroy
        public void destroy() {
            destroyOrder.add("destroy:C");
        }
    }

    public static class FlakyConstructorBean {
        private static final AtomicInteger constructCount = new AtomicInteger();

        public FlakyConstructorBean() {
            if (constructCount.incrementAndGet() == 1) {
                throw new IllegalStateException("first construction fails");
            }
        }

        static void reset() {
            constructCount.set(0);
        }
    }

    public static class FlakyInitBean {
        private static final AtomicInteger constructCount = new AtomicInteger();
        private static final AtomicInteger initCount = new AtomicInteger();

        public FlakyInitBean() {
            constructCount.incrementAndGet();
        }

        @Init
        public void init() {
            if (initCount.incrementAndGet() == 1) {
                throw new IllegalStateException("first init fails");
            }
        }

        static void reset() {
            constructCount.set(0);
            initCount.set(0);
        }
    }

    public static class PrototypeWithDestroy {
        private static final AtomicInteger destroyCount = new AtomicInteger();

        public PrototypeWithDestroy() {}

        @Destroy
        public void destroy() {
            destroyCount.incrementAndGet();
        }
    }

    private static final class InvalidCallbackProbe {
        private static final AtomicInteger constructCount = new AtomicInteger();
        private static final AtomicInteger callbackCount = new AtomicInteger();

        static void reset() {
            constructCount.set(0);
            callbackCount.set(0);
        }
    }

    public static class TwoInitBean {
        public TwoInitBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Init
        public void firstInit() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }

        @Init
        public void secondInit() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }
    }

    public static class TwoDestroyBean {
        public TwoDestroyBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Destroy
        public void firstDestroy() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }

        @Destroy
        public void secondDestroy() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }
    }

    public static class ParameterizedInitBean {
        public ParameterizedInitBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Init
        public void init(String arg) {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }
    }

    public static class NonVoidDestroyBean {
        public NonVoidDestroyBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Destroy
        public String destroy() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
            return "not-void";
        }
    }

    public static class StaticInitBean {
        public StaticInitBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Init
        public static void init() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }
    }

    public static class PrivateDestroyBean {
        public PrivateDestroyBean() {
            InvalidCallbackProbe.constructCount.incrementAndGet();
        }

        @Destroy
        private void destroy() {
            InvalidCallbackProbe.callbackCount.incrementAndGet();
        }
    }

    public static class ValidLifecycleBean {
        private static final AtomicInteger initCount = new AtomicInteger();
        private static final AtomicInteger destroyCount = new AtomicInteger();

        public ValidLifecycleBean() {}

        @Init
        public void init() {
            initCount.incrementAndGet();
        }

        @Destroy
        public void destroy() {
            destroyCount.incrementAndGet();
        }

        static void reset() {
            initCount.set(0);
            destroyCount.set(0);
        }
    }
}
