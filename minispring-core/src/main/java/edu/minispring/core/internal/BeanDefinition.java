package edu.minispring.core.internal;

import edu.minispring.core.ScopeType;

public record BeanDefinition(String name, Class<?> implementation, ScopeType scope) {
}
// bean结构 :name 找到指定bean的索引(唯一)
// implementation:创建指定class的对象
// scope:作用域
// SINGLETON单例：同一个bean只有一个实例
// PROTOTYPE原型：每个getbean都有一个新实例
