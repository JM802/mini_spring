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
 * Default {@link ManagedBeanFactory} supporting constructor injection, scope strategies,
 * lifecycle callbacks, circular dependency detection, and proxy enhancement delegation.
 */
public class DefaultBeanFactory implements ManagedBeanFactory {
    private final BeanDefinitionRegistry registry;
    private final BeanEnhancer enhancer;
    private final Scope singletonScope = new SingletonScope();
    private final Scope prototypeScope = new PrototypeScope();
    private final LinkedHashSet<String> creatingBeans = new LinkedHashSet<>();
    private final List<SingletonInstance> initializedSingletons = new ArrayList<>();
    private boolean closed = false;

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
        List<BeanDefinition> candidates = registry.findByType(type);
        if (candidates == null || candidates.isEmpty()) {
            throw new NoSuchBeanException("No bean registered for type " + type.getName());
        }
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
        return type.cast(bean);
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

    private Object resolveBean(BeanDefinition definition) {
        if (definition == null || definition.scope() == null) {
            throw new BeanCreationException("Invalid bean definition: " + definition);
        }
        Scope scope = definition.scope() == ScopeType.SINGLETON ? singletonScope : prototypeScope;
        return scope.get(definition.name(), () -> createBean(definition));
    }

    private Object createBean(BeanDefinition definition) {
        String name = definition.name();
        if (creatingBeans.contains(name)) {
            throw new CircularDependencyException(
                    "Circular dependency detected: " + buildCircularPath(name));
        }

        Class<?> impl = definition.implementation();
        validateConcreteClass(name, impl);
        Constructor<?> constructor = findUniquePublicConstructor(name, impl);
        LifecycleCallbacks callbacks = inspectLifecycleCallbacks(name, impl);

        creatingBeans.add(name);
        try {
            Parameter[] parameters = constructor.getParameters();
            Object[] args = new Object[parameters.length];
            for (int i = 0; i < parameters.length; i++) {
                args[i] = resolveDependency(name, parameters[i]);
            }

            Object rawTarget = instantiate(name, constructor, args);
            invokeInit(name, rawTarget, callbacks.initMethod());
            Object exposed = enhanceTarget(name, rawTarget);

            if (definition.scope() == ScopeType.SINGLETON) {
                initializedSingletons.add(new SingletonInstance(name, rawTarget, callbacks.destroyMethod()));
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
        if (constructors.length != 1) {
            throw new BeanCreationException("Bean '" + name + "' (" + impl.getName()
                    + ") must declare exactly one public constructor, found " + constructors.length);
        }
        return constructors[0];
    }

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

    private Object resolveDependency(String ownerBeanName, Parameter parameter) {
        Class<?> paramType = parameter.getType();
        Qualifier qualifier = parameter.getAnnotation(Qualifier.class);
        if (qualifier != null) {
            String qualifiedName = qualifier.value();
            if (qualifiedName == null || qualifiedName.isBlank()) {
                throw new BeanCreationException(
                        "Bean '" + ownerBeanName + "' has @Qualifier with blank value");
            }
            BeanDefinition targetDef = registry.findByName(qualifiedName);
            if (targetDef == null) {
                throw new NoSuchBeanException("No bean registered with name '" + qualifiedName + "'");
            }
            if (!paramType.isAssignableFrom(targetDef.implementation())) {
                throw new BeanTypeException("Qualified bean '" + qualifiedName + "' of type "
                        + targetDef.implementation().getName()
                        + " is not assignable to parameter type " + paramType.getName());
            }
            Object resolved = resolveBean(targetDef);
            if (!paramType.isInstance(resolved)) {
                throw new BeanTypeException("Qualified bean '" + qualifiedName + "' of runtime type "
                        + resolved.getClass().getName()
                        + " is not assignable to parameter type " + paramType.getName());
            }
            return resolved;
        }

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
        Object resolved = resolveBean(targetDef);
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
            return constructor.newInstance(args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new BeanCreationException("Constructor failed for bean '" + name + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new BeanCreationException("Failed to instantiate bean '" + name + "'", e);
        }
    }

    private static void invokeInit(String name, Object target, Method initMethod) {
        if (initMethod == null) {
            return;
        }
        try {
            initMethod.trySetAccessible();
            initMethod.invoke(target);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new BeanCreationException("@Init method failed for bean '" + name + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new BeanCreationException("Failed to invoke @Init method for bean '" + name + "'", e);
        }
    }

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

    private record SingletonInstance(String name, Object rawTarget, Method destroyMethod) {}

    private record LifecycleCallbacks(Method initMethod, Method destroyMethod) {}

    private record MethodSignature(String name, List<Class<?>> parameterTypes) {}
}
