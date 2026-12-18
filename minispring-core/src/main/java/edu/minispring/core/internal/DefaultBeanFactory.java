package edu.minispring.core.internal;

import edu.minispring.core.AmbiguousBeanException;
import edu.minispring.core.BeanCreationException;
import edu.minispring.core.BeanDestructionException;
import edu.minispring.core.BeanTypeException;
import edu.minispring.core.CircularDependencyException;
import edu.minispring.core.ContextStateException;
import edu.minispring.core.Destroy;
import edu.minispring.core.Init;
import edu.minispring.core.MiniSpringException;
import edu.minispring.core.NoSuchBeanException;
import edu.minispring.core.Qualifier;
import edu.minispring.core.ScopeType;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Default {@link ManagedBeanFactory} supporting constructor injection, scope
 * strategies,
 * lifecycle callbacks, circular dependency detection, and proxy enhancement
 * delegation.
 */
public class DefaultBeanFactory implements ManagedBeanFactory {
    private final BeanDefinitionRegistry registry;
    private final BeanEnhancer enhancer;// AOP
    private final Scope singletonScope = new SingletonScope();// 单例
    private final Scope prototypeScope = new PrototypeScope();// 原型
    private final LinkedHashSet<String> creatingBeans = new LinkedHashSet<>();// 正在创建的bean名字
    private final List<SingletonInstance> initializedSingletons = new ArrayList<>();// 保存已经完成创建流程的单例及其销毁方法
    private boolean closed = false;// 标记工厂是否已经关闭

    public DefaultBeanFactory(BeanDefinitionRegistry registry, BeanEnhancer enhancer) {
        if (registry == null) {
            throw new IllegalArgumentException("BeanDefinitionRegistry must not be null");
        }
        if (enhancer == null) {
            throw new IllegalArgumentException("BeanEnhancer must not be null");
        }
        this.registry = registry;
        this.enhancer = enhancer;
    }

    // 根据name找到对应的beandefinition
    @Override
    public Object getBean(String name) {
        ensureOpen();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean name must not be null or blank");
        }
        BeanDefinition definition = registry.findByName(name);
        if (definition == null) {
            throw new NoSuchBeanException("No bean registered with name '" + name + "'");
        }
        return resolveBean(definition);
    }

    @Override
    public <T> T getBean(Class<T> type) {
        ensureOpen();
        if (type == null) {
            throw new IllegalArgumentException("Bean type must not be null");
        }
        // candidate只允许为1
        List<BeanDefinition> candidates = registry.findByType(type);
        if (candidates == null || candidates.isEmpty()) {
            throw new NoSuchBeanException("No bean registered for type " + type.getName());
        }
        // 只允许一个子类，不允许多个type
        if (candidates.size() > 1) {
            String candidateNames = candidates.stream()
                    .map(BeanDefinition::name)
                    .collect(Collectors.joining(", "));
            throw new AmbiguousBeanException(
                    "Multiple beans found for type " + type.getName() + ": [" + candidateNames + "]");
        }
        BeanDefinition definition = candidates.get(0);
        Object bean = resolveBean(definition);
        if (!type.isInstance(bean)) {
            throw new BeanTypeException("Bean '" + definition.name() + "' of runtime type "
                    + bean.getClass().getName() + " is not assignable to requested type " + type.getName());
        }
        return type.cast(bean);// AOP后返回的可能是代理对象而不是原始对象
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        List<SingletonInstance> toDestroy = List.copyOf(initializedSingletons);
        initializedSingletons.clear();
        singletonScope.clear();
        prototypeScope.clear();
        creatingBeans.clear();

        List<String> failedBeans = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();
        for (int i = toDestroy.size() - 1; i >= 0; i--) {
            SingletonInstance instance = toDestroy.get(i);
            Method destroyMethod = instance.destroyMethod();
            if (destroyMethod == null) {
                continue;
            }
            try {
                destroyMethod.trySetAccessible();
                destroyMethod.invoke(instance.rawTarget());
            } catch (InvocationTargetException e) {
                failedBeans.add(instance.name());
                failures.add(e.getCause() != null ? e.getCause() : e);
            } catch (Throwable t) {
                failedBeans.add(instance.name());
                failures.add(t);
            }
        }
        if (!failures.isEmpty()) {
            BeanDestructionException exception = new BeanDestructionException(
                    "Failed to destroy singleton bean(s): " + String.join(", ", failedBeans),
                    failures.get(0));
            for (int i = 1; i < failures.size(); i++) {
                exception.addSuppressed(failures.get(i));
            }
            throw exception;
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new ContextStateException("BeanFactory is closed");
        }
    }

    // 返回单例还是创建新对象
    private Object resolveBean(BeanDefinition definition) {
        if (definition == null || definition.scope() == null) {
            throw new BeanCreationException("Invalid bean definition: " + definition);
        }
        Scope scope = definition.scope() == ScopeType.SINGLETON ? singletonScope : prototypeScope;
        return scope.get(definition.name(), () -> createBean(definition));// 策略模式，scope采取不同的对象获取策略
    }

    private Object createBean(BeanDefinition definition) {
        String name = definition.name();
        // 防止循环依赖问题
        if (creatingBeans.contains(name)) {
            throw new CircularDependencyException(
                    "Circular dependency detected: " + buildCircularPath(name));
        }

        Class<?> impl = definition.implementation(); // 获取class对象
        validateConcreteClass(name, impl);// 是否是具体类
        Constructor<?> constructor = findUniquePublicConstructor(name, impl);// 返回所有构造器，且只允许一个
        LifecycleCallbacks callbacks = inspectLifecycleCallbacks(name, impl);// 获取生命周期方法

        creatingBeans.add(name);// 正在创建name的bean
        try {
            Parameter[] parameters = constructor.getParameters();// 构造器参数信息
            Object[] args = new Object[parameters.length];// 真正的参数对象，需要创建或者获取的
            for (int i = 0; i < parameters.length; i++) {
                args[i] = resolveDependency(name, parameters[i]);
            } // 解析各个参数依赖，每个参数具体是哪个class对象，然后真正获取或者创建对应的对象

            Object rawTarget = instantiate(name, constructor, args);// 真正创建所有对象
            invokeInit(name, rawTarget, callbacks.initMethod());// 执行初始化方法
            Object exposed = enhanceTarget(name, rawTarget);// AOP，rawtarget只是原始bean对象，exposed是AOP的对象

            if (definition.scope() == ScopeType.SINGLETON) {
                initializedSingletons.add(new SingletonInstance(name, rawTarget, callbacks.destroyMethod()));
                // name 原始bean 销毁方法
            }
            return exposed;
        } finally {
            creatingBeans.remove(name);
        }
    }

    private String buildCircularPath(String repeatedBean) {
        StringBuilder path = new StringBuilder();
        for (String bean : creatingBeans) {
            if (path.length() > 0) {
                path.append('\u2192');
            }
            path.append(bean);
        }
        path.append('\u2192').append(repeatedBean);
        return path.toString();
    }

    private static void validateConcreteClass(String name, Class<?> impl) {
        if (impl == null || impl.isInterface() || impl.isAnnotation() || impl.isEnum()
                || impl.isPrimitive() || impl.isArray() || Modifier.isAbstract(impl.getModifiers())) {
            throw new BeanCreationException(
                    "Bean '" + name + "' implementation is not a concrete class: " + impl);
        }
    }

    private static Constructor<?> findUniquePublicConstructor(String name, Class<?> impl) {
        Constructor<?>[] constructors = impl.getConstructors();
        // 构造器数量不能大于1，恰好一个public
        if (constructors.length != 1) {
            throw new BeanCreationException("Bean '" + name + "' (" + impl.getName()
                    + ") must declare exactly one public constructor, found " + constructors.length);
        }
        return constructors[0];
    }

    // 找到init destory两个方法
    private static LifecycleCallbacks inspectLifecycleCallbacks(String name, Class<?> impl) {
        Method initMethod = null;
        Method destroyMethod = null;
        Set<MethodSignature> seenPublicOverridable = new HashSet<>();

        for (Class<?> current = impl; current != null && current != Object.class; current = current.getSuperclass()) {
            boolean isConcreteClass = (current == impl);
            for (Method method : current.getDeclaredMethods()) {
                if (method.isSynthetic() || method.isBridge()) {
                    continue;
                }
                boolean isPublic = Modifier.isPublic(method.getModifiers());
                boolean isStatic = Modifier.isStatic(method.getModifiers());
                if (!isConcreteClass && !isPublic) {
                    continue;
                }
                MethodSignature signature = new MethodSignature(method.getName(), List.of(method.getParameterTypes()));
                if (!isConcreteClass && !isStatic && seenPublicOverridable.contains(signature)) {
                    continue;
                }
                if (isPublic && !isStatic) {
                    seenPublicOverridable.add(signature);
                }

                if (method.isAnnotationPresent(Init.class)) {
                    validateLifecycleMethod(name, impl, method, "@Init", isPublic, isStatic);
                    if (initMethod != null) {
                        throw new BeanCreationException(
                                "Bean '" + name + "' (" + impl.getName() + ") declares multiple @Init methods");
                    }
                    initMethod = method;
                }
                if (method.isAnnotationPresent(Destroy.class)) {
                    validateLifecycleMethod(name, impl, method, "@Destroy", isPublic, isStatic);
                    if (destroyMethod != null) {
                        throw new BeanCreationException(
                                "Bean '" + name + "' (" + impl.getName() + ") declares multiple @Destroy methods");
                    }
                    destroyMethod = method;
                }
            }
        }
        return new LifecycleCallbacks(initMethod, destroyMethod);
    }

    private static void validateLifecycleMethod(
            String beanName,
            Class<?> impl,
            Method method,
            String annotationName,
            boolean isPublic,
            boolean isStatic) {
        if (!isPublic || isStatic || method.getParameterCount() != 0 || method.getReturnType() != void.class) {
            throw new BeanCreationException("Bean '" + beanName + "' (" + impl.getName() + ") "
                    + annotationName + " method '" + method.getName()
                    + "' must be public, non-static, no-arg, and return void");
        }
    }

    // 需要根据参数真正获取一个对象，但是这里只是一个参数的对象，在instantiate才真正创建最后的对象
    private Object resolveDependency(String ownerBeanName, Parameter parameter) {
        Class<?> paramType = parameter.getType();
        Qualifier qualifier = parameter.getAnnotation(Qualifier.class);// 申明优先
        if (qualifier != null) {
            String qualifiedName = qualifier.value();
            if (qualifiedName == null || qualifiedName.isBlank()) {
                throw new BeanCreationException(
                        "Bean '" + ownerBeanName + "' has @Qualifier with blank value");
            }
            BeanDefinition targetDef = registry.findByName(qualifiedName);// 按照名字找beandefinition
            if (targetDef == null) {
                throw new NoSuchBeanException("No bean registered with name '" + qualifiedName + "'");
            }
            if (!paramType.isAssignableFrom(targetDef.implementation())) {
                throw new BeanTypeException("Qualified bean '" + qualifiedName + "' of type "
                        + targetDef.implementation().getName()
                        + " is not assignable to parameter type " + paramType.getName());
            }
            Object resolved = resolveBean(targetDef);// 按照单例或者原型创建对象
            if (!paramType.isInstance(resolved)) {
                throw new BeanTypeException("Qualified bean '" + qualifiedName + "' of runtime type "
                        + resolved.getClass().getName()
                        + " is not assignable to parameter type " + paramType.getName());
            }
            return resolved;
        }

        // 没有优先级注解，直接根据类型找然后根据单例或者原型创建或者复用bean
        List<BeanDefinition> candidates = registry.findByType(paramType);
        if (candidates == null || candidates.isEmpty()) {
            throw new NoSuchBeanException(
                    "No bean registered for dependency type " + paramType.getName()
                            + " required by '" + ownerBeanName + "'");
        }
        if (candidates.size() > 1) {
            String candidateNames = candidates.stream()
                    .map(BeanDefinition::name)
                    .collect(Collectors.joining(", "));
            throw new AmbiguousBeanException(
                    "Multiple beans found for dependency type " + paramType.getName()
                            + " required by '" + ownerBeanName + "': [" + candidateNames + "]");
        }
        BeanDefinition targetDef = candidates.get(0);
        Object resolved = resolveBean(targetDef);// 这里是创建或者获取bean
        if (!paramType.isInstance(resolved)) {
            throw new BeanTypeException("Dependency bean '" + targetDef.name() + "' of runtime type "
                    + resolved.getClass().getName()
                    + " is not assignable to parameter type " + paramType.getName());
        }
        return resolved;
    }

    private static Object instantiate(String name, Constructor<?> constructor, Object[] args) {
        try {
            constructor.trySetAccessible();
            return constructor.newInstance(args);// 使用已经准备好的依赖对象，反射创建当前 Bean
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new BeanCreationException("Constructor failed for bean '" + name + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new BeanCreationException("Failed to instantiate bean '" + name + "'", e);
        }
    }

    // 初始化方法
    private static void invokeInit(String name, Object target, Method initMethod) {
        if (initMethod == null) {
            return;
        }
        try {
            initMethod.trySetAccessible();
            initMethod.invoke(target);// 对target执行初始化方法
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new BeanCreationException("@Init method failed for bean '" + name + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new BeanCreationException("Failed to invoke @Init method for bean '" + name + "'", e);
        }
    }

    // AOP增强
    private Object enhanceTarget(String name, Object rawTarget) {
        Object exposed;
        try {
            exposed = enhancer.enhance(name, rawTarget);
        } catch (MiniSpringException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new BeanCreationException("Enhancer failed for bean '" + name + "'", e);
        }
        if (exposed == null) {
            throw new BeanCreationException("BeanEnhancer returned null for bean '" + name + "'");
        }
        return exposed;
    }

    private record SingletonInstance(String name, Object rawTarget, Method destroyMethod) {
    }

    private record LifecycleCallbacks(Method initMethod, Method destroyMethod) {
    }

    private record MethodSignature(String name, List<Class<?>> parameterTypes) {
    }
}
