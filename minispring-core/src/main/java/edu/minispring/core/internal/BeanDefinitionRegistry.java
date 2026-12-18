package edu.minispring.core.internal;

import edu.minispring.core.BeanCreationException;
import edu.minispring.core.DuplicateBeanException;
import edu.minispring.core.NoSuchBeanException;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BeanDefinitionRegistry {
    private final Map<String, BeanDefinition> entries = new LinkedHashMap<>(); // bean名称找到beandefinition
    // key：name value：bean

    // 注册单个bean
    public void register(BeanDefinition definition) {
        if (definition == null)
            throw new IllegalArgumentException("Null definition");
        registerAll(List.of(definition));// 复用逻辑
    }

    public void registerAll(List<BeanDefinition> definitions) {
        if (definitions == null)
            throw new IllegalArgumentException("Null definitions");
        Map<String, BeanDefinition> staged = new LinkedHashMap<>();// 临时存放本次准备注册的bean,防止中间有一个bean错误，导致部分注册问题
        for (BeanDefinition definition : definitions) {
            validate(definition);
            String name = definition.name();
            if (entries.containsKey(name) || staged.putIfAbsent(name, definition) != null) {
                throw new DuplicateBeanException("Duplicate bean: " + name);
            } // 和entries或者staged重名
        }
        entries.putAll(staged);// 只有staged都无异常才正式注册，否则全部注册失败
    }

    private void validate(BeanDefinition definition) {
        if (definition == null || definition.name() == null || definition.name().isBlank()
                || definition.implementation() == null || definition.scope() == null) {
            throw new IllegalArgumentException("Invalid bean definition");
        } // 内容为空
        Class<?> type = definition.implementation();
        if (type.isInterface() || type.isAnnotation() || type.isEnum() || type.isPrimitive()
                || type.isArray() || Modifier.isAbstract(type.getModifiers())) {
            throw new BeanCreationException("Not a concrete class: " + type);
        } // 接口 注解 枚举 基本类型 数组 抽象类都不能作为implementation
    }

    public BeanDefinition findByName(String name) {
        BeanDefinition definition = entries.get(name);
        if (definition == null)
            throw new NoSuchBeanException("No bean: " + name);
        return definition;
    }

    // 根据类型查找自己的类 子类 实现类
    public List<BeanDefinition> findByType(Class<?> type) {
        return entries.values().stream().filter(d -> type.isAssignableFrom(d.implementation())).toList();// 是否能够在依赖注入时，子类或者实现类赋值给父类或接口，stream相当于for匹配，可能有多个结果
    }

    // 获取所有bean定义
    public List<BeanDefinition> definitions() {
        return List.copyOf(entries.values());
    }

    // 清除所有beandefinition，但是不会删除bean实例
    public void clear() {
        entries.clear();
    }
}
