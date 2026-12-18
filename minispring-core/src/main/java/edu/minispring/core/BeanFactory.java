package edu.minispring.core;

public interface BeanFactory {
    Object getBean(String name);

    <T> T getBean(Class<T> type);
}
