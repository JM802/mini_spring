package edu.minispring.tests;

import edu.minispring.core.BeanAccessStats;
import edu.minispring.core.BeanCreationException;
import edu.minispring.core.BeanTypeException;
import edu.minispring.core.Destroy;
import edu.minispring.core.DuplicateBeanException;
import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.Monitored;
import edu.minispring.core.NoSuchBeanException;
import edu.minispring.core.Qualifier;
import edu.minispring.core.ScopeType;
import edu.minispring.core.TraceSink;
import edu.minispring.core.internal.UnmeteredFactoryFixture;
import edu.minispring.core.internal.UnmeteredFactoryFixture.Registration;
import edu.minispring.tests.fixtures.scan.discovery.components.ScanDependency;
import edu.minispring.tests.fixtures.scan.discovery.components.ScannedOperation;
import edu.minispring.tests.fixtures.scan.discovery.components.ScannedService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CoreIntegrationTest {
    private static final String DISCOVERY_PACKAGE = "edu.minispring.tests.fixtures.scan.discovery";
    private static final String DUPLICATES_PACKAGE = "edu.minispring.tests.fixtures.scan.duplicates";
    private static final String SERVICE_NAME = "scannedService";
    private static final String DEPENDENCY_NAME = "scanDependency";
    private static final String PROTOTYPE_NAME = "prototypeService";
    private static final String CONSUMER_NAME = "serviceConsumer";
    private static final List<String> MONITORED_CALL =
            List.of("log-enter", "timer-start", "target", "elapsed-nanos", "timer-end", "log-exit");

    @Test
    @DisplayName("T01 真实容器支持按名称和业务接口获取 Bean")
    void findsRegisteredBeanByNameAndInterface() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("greeting", PlainGreeting.class, ScopeType.SINGLETON);
            context.start();

            Greeting byName = assertInstanceOf(Greeting.class, context.getBean("greeting"));
            Greeting byType = context.getBean(Greeting.class);

            assertSame(byName, byType, "名称和接口应解析到同一个已注册单例");
            assertEquals("hello", byType.greet());
        }
    }

    @Test
    @DisplayName("T11 构造器按业务接口注入代理，按实现类查找失败")
    void injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup() {
        RecordingTraceSink trace = new RecordingTraceSink();
        try (MiniApplicationContext context = new MiniApplicationContext(trace)) {
            registerServiceAndDependency(context);
            context.register(CONSUMER_NAME, ServiceConsumer.class, ScopeType.SINGLETON);
            context.start();

            ScannedOperation injected = context.getBean(ServiceConsumer.class).operation();

            assertSame(context.getBean(ScannedOperation.class), injected, "注入和公开获取应使用同一个代理");
            assertMonitoredCall(injected, trace);
            assertThrows(BeanTypeException.class, () -> context.getBean(ScannedService.class));
        }
    }

    @Test
    @DisplayName("T12 成功和失败分别计数，已获取的统计快照保持原值")
    void countsExternalLookupsAndKeepsOlderSnapshotsUnchanged() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("greeting", PlainGreeting.class, ScopeType.SINGLETON);
            context.start();
            assertEquals(new BeanAccessStats(0, 0, 0), context.getBeanAccessStats());

            assertInstanceOf(Greeting.class, context.getBean("greeting"));
            assertEquals("hello", context.getBean(Greeting.class).greet());
            BeanAccessStats oldSnapshot = context.getBeanAccessStats();
            assertEquals(new BeanAccessStats(2, 2, 0), oldSnapshot);

            assertThrows(NoSuchBeanException.class, () -> context.getBean("missingBean"));

            assertEquals(new BeanAccessStats(3, 2, 1), context.getBeanAccessStats());
            assertEquals(new BeanAccessStats(2, 2, 0), oldSnapshot, "后续查询不应改动旧快照");
        }
    }

    @Test
    @DisplayName("T13 递归注入只计一次，访问统计保留代理和作用域语义")
    void countsRecursiveLookupOnceAndPreservesFactorySemantics() {
        List<Registration> beans = List.of(
                new Registration(DEPENDENCY_NAME, ScanDependency.class, ScopeType.SINGLETON),
                new Registration(SERVICE_NAME, ScannedService.class, ScopeType.SINGLETON),
                new Registration(PROTOTYPE_NAME, ScannedService.class, ScopeType.PROTOTYPE),
                new Registration(CONSUMER_NAME, ServiceConsumer.class, ScopeType.SINGLETON));
        RecordingTraceSink decoratedTrace = new RecordingTraceSink();
        try (MiniApplicationContext context = new MiniApplicationContext(decoratedTrace)) {
            int beforeLookup = ScannedService.constructionCount();
            for (Registration bean : beans) {
                context.register(bean.name(), bean.implementation(), bean.scope());
            }
            context.start();
            assertEquals(new BeanAccessStats(0, 0, 0), context.getBeanAccessStats());
            assertEquals(beforeLookup, ScannedService.constructionCount(), "注册和启动不应创建服务");

            // 唯一一次外部获取触发 Consumer → Service → Dependency 的递归装配。
            ServiceConsumer consumer = context.getBean(ServiceConsumer.class);
            assertEquals(beforeLookup + 1, ScannedService.constructionCount(), "获取 Consumer 应递归创建服务");
            assertEquals(new BeanAccessStats(1, 1, 0), context.getBeanAccessStats());
            assertScopesAndProxyBehavior(context::getBean, consumer, decoratedTrace);
        }

        // 使用相同定义和真实增强器，绕过统计装饰器取得对照结果。
        RecordingTraceSink unmeteredTrace = new RecordingTraceSink();
        UnmeteredFactoryFixture.withFactory(beans, unmeteredTrace, factory ->
                assertScopesAndProxyBehavior(factory::getBean, factory.getBean(ServiceConsumer.class), unmeteredTrace));
        assertEquals(unmeteredTrace.events, decoratedTrace.events, "装饰前后的拦截轨迹应相同");
    }

    @Test
    @DisplayName("S01 扫描递归发现子包组件，首次获取时才构造并注入")
    void scansChildPackageAndInjectsDiscoveredBeanLazily() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            int beforeScan = ScannedService.constructionCount();
            context.scan(DISCOVERY_PACKAGE);
            assertEquals(beforeScan, ScannedService.constructionCount(), "扫描阶段只注册定义");
            context.start();
            assertEquals(beforeScan, ScannedService.constructionCount(), "启动阶段也不应提前构造");

            ScannedOperation byName = assertInstanceOf(ScannedOperation.class, context.getBean(SERVICE_NAME));
            assertSame(byName, context.getBean(ScannedOperation.class));
            assertSame(context.getBean(ScanDependency.class), byName.dependency(), "构造器应注入扫描到的依赖");
            assertEquals(beforeScan + 1, ScannedService.constructionCount(), "首次获取后只构造一个单例");
            assertThrows(NoSuchBeanException.class, () -> context.getBean("unannotatedComponent"));
            assertThrows(NoSuchBeanException.class, () -> context.getBean("abstractComponent"));
        }
    }

    @Test
    @DisplayName("S02 扫描和显式注册的初始化、注入与代理行为一致")
    void scannedAndExplicitBeansHaveEquivalentLifecycleAndAop() {
        RecordingTraceSink scannedTrace = new RecordingTraceSink();
        RecordingTraceSink explicitTrace = new RecordingTraceSink();
        try (MiniApplicationContext scanned = new MiniApplicationContext(scannedTrace);
             MiniApplicationContext explicit = new MiniApplicationContext(explicitTrace)) {
            scanned.scan(DISCOVERY_PACKAGE);
            registerServiceAndDependency(explicit);
            scanned.start();
            explicit.start();

            ScannedOperation fromScan = scanned.getBean(ScannedOperation.class);
            ScannedOperation fromRegistration = explicit.getBean(ScannedOperation.class);
            assertSame(fromScan, scanned.getBean(ScannedOperation.class));
            assertSame(fromRegistration, explicit.getBean(ScannedOperation.class));
            assertSame(scanned.getBean(ScanDependency.class), fromScan.dependency());
            assertSame(explicit.getBean(ScanDependency.class), fromRegistration.dependency());
            assertEquals(1, fromScan.initializationCount());
            assertEquals(1, fromRegistration.initializationCount());

            assertMonitoredCall(fromScan, scannedTrace);
            assertMonitoredCall(fromRegistration, explicitTrace);
            assertEquals(explicitTrace.events, scannedTrace.events);
        }
    }

    @Test
    @DisplayName("S03 与显式注册重名时，本次扫描整批拒绝")
    void scanCollisionPreservesExistingRegistrationAndRejectsOtherCandidates() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register(SERVICE_NAME, PlainGreeting.class, ScopeType.SINGLETON);

            assertThrows(DuplicateBeanException.class, () -> context.scan(DISCOVERY_PACKAGE));
            context.start();

            assertInstanceOf(PlainGreeting.class, context.getBean(SERVICE_NAME));
            assertThrows(NoSuchBeanException.class, () -> context.getBean(DEPENDENCY_NAME));
        }
    }

    @Test
    @DisplayName("S03 两个子包存在同名组件时，本次扫描整批拒绝")
    void scanCollisionBetweenChildPackagesRejectsTheWholeBatch() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("existingGreeting", PlainGreeting.class, ScopeType.SINGLETON);

            assertThrows(DuplicateBeanException.class, () -> context.scan(DUPLICATES_PACKAGE));
            context.start();

            assertInstanceOf(PlainGreeting.class, context.getBean("existingGreeting"));
            assertThrows(NoSuchBeanException.class, () -> context.getBean("sharedComponent"));
            assertThrows(NoSuchBeanException.class, () -> context.getBean("uniqueComponent"));
        }
    }

    @Test
    @DisplayName("X05 真实容器拒绝无业务接口的受监控 Bean")
    void rejectsMonitoredBeanWithoutInterface() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("invalidMonitored", NoInterfaceMonitoredBean.class, ScopeType.SINGLETON);
            context.register("greeting", PlainGreeting.class, ScopeType.SINGLETON);
            context.start();

            // 通过真实容器入口获取，而非直接调用增强器，验证异常穿透工厂和统计装饰器。
            BeanCreationException byName = assertThrows(BeanCreationException.class,
                    () -> context.getBean("invalidMonitored"));
            assertTrue(byName.getMessage().contains("invalidMonitored"));
            assertTrue(byName.getMessage().contains(NoInterfaceMonitoredBean.class.getName()));

            // 按类型再次获取仍应失败，不能缓存上一次创建失败的目标。
            assertThrows(BeanCreationException.class, () -> context.getBean(NoInterfaceMonitoredBean.class));
            assertEquals("hello", context.getBean(Greeting.class).greet(), "其他 Bean 仍可正常获取");
        }
    }

    @Test
    @DisplayName("X09 两个真实容器的单例隔离，关闭时不销毁 prototype")
    void isolatesContextsAndDoesNotDestroyPrototype() {
        DestroyProbe firstSingleton;
        DestroyProbe secondSingleton;
        DestroyProbe firstPrototype;
        DestroyProbe secondPrototype;
        try (MiniApplicationContext first = new MiniApplicationContext();
             MiniApplicationContext second = new MiniApplicationContext()) {
            first.register("shared", DestroyProbe.class, ScopeType.SINGLETON);
            second.register("shared", DestroyProbe.class, ScopeType.SINGLETON);
            first.register("prototype", DestroyProbe.class, ScopeType.PROTOTYPE);
            first.start();
            second.start();

            firstSingleton = assertInstanceOf(DestroyProbe.class, first.getBean("shared"));
            secondSingleton = assertInstanceOf(DestroyProbe.class, second.getBean("shared"));
            assertSame(firstSingleton, first.getBean("shared"), "同一容器复用 singleton");
            assertSame(secondSingleton, second.getBean("shared"));
            assertNotSame(firstSingleton, secondSingleton, "不同容器的同名 singleton 必须隔离");

            firstPrototype = assertInstanceOf(DestroyProbe.class, first.getBean("prototype"));
            secondPrototype = assertInstanceOf(DestroyProbe.class, first.getBean("prototype"));
            assertNotSame(firstPrototype, secondPrototype);
            assertNotSame(firstSingleton, firstPrototype);
        }

        // singleton 是正向对照：证明容器确实执行销毁，而不是所有回调都未运行。
        assertEquals(1, firstSingleton.destroyCount);
        assertEquals(1, secondSingleton.destroyCount);
        assertEquals(0, firstPrototype.destroyCount, "容器不负责销毁 prototype");
        assertEquals(0, secondPrototype.destroyCount);
    }

    private static void registerServiceAndDependency(MiniApplicationContext context) {
        context.register(DEPENDENCY_NAME, ScanDependency.class, ScopeType.SINGLETON);
        context.register(SERVICE_NAME, ScannedService.class, ScopeType.SINGLETON);
    }

    private static void assertScopesAndProxyBehavior(Function<String, Object> getBean, ServiceConsumer consumer,
                                                     RecordingTraceSink trace) {
        ScannedOperation singleton = consumer.operation();
        assertSame(singleton, getBean.apply(SERVICE_NAME), "singleton 应重用注入时得到的代理");
        assertSame(getBean.apply(DEPENDENCY_NAME), singleton.dependency(), "递归注入应使用同一单例依赖");

        ScannedOperation firstPrototype = assertInstanceOf(ScannedOperation.class, getBean.apply(PROTOTYPE_NAME));
        ScannedOperation secondPrototype = assertInstanceOf(ScannedOperation.class, getBean.apply(PROTOTYPE_NAME));
        assertNotSame(firstPrototype, secondPrototype, "prototype 每次都应返回新的代理");
        assertMonitoredCall(singleton, trace);
        assertMonitoredCall(firstPrototype, trace);
        assertMonitoredCall(secondPrototype, trace);
    }

    private static void assertMonitoredCall(ScannedOperation operation, RecordingTraceSink trace) {
        assertTrue(Proxy.isProxyClass(operation.getClass()), "返回给调用方的对象应为 JDK 代理");
        operation.dependency().observeCallsWith(trace);
        int previousEvents = trace.events.size();
        int previousMeasurements = trace.elapsedNanos.size();

        assertEquals("scan-ready", operation.execute());

        assertEquals(MONITORED_CALL, trace.events.subList(previousEvents, trace.events.size()));
        assertEquals(previousMeasurements + 1, trace.elapsedNanos.size(), "每次调用上报一次耗时");
        assertTrue(trace.elapsedNanos.getLast() >= 0, "耗时应为非负纳秒数");
    }

    public interface Greeting {
        String greet();
    }

    public static class PlainGreeting implements Greeting {
        @Override
        public String greet() {
            return "hello";
        }
    }

    public static class NoInterfaceMonitoredBean {
        @Monitored
        public String execute() {
            return "hello";
        }
    }

    public static class DestroyProbe {
        private int destroyCount;

        @Destroy
        public void destroy() {
            destroyCount++;
        }
    }

    public static class ServiceConsumer {
        private final ScannedOperation operation;

        public ServiceConsumer(@Qualifier(SERVICE_NAME) ScannedOperation operation) {
            this.operation = operation;
        }

        public ScannedOperation operation() {
            return operation;
        }
    }

    private static final class RecordingTraceSink implements TraceSink {
        private final List<String> events = new ArrayList<>();
        private final List<Long> elapsedNanos = new ArrayList<>();

        @Override
        public void record(String entry) {
            events.add(entry);
        }

        @Override
        public void recordElapsedNanos(long nanos) {
            // 把耗时回调放入同一份轨迹，验证它发生在 timer-end 之前。
            events.add("elapsed-nanos");
            elapsedNanos.add(nanos);
        }
    }
}
