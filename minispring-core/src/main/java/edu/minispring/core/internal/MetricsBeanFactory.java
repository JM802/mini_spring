package edu.minispring.core.internal;

import edu.minispring.core.BeanAccessStats;
import edu.minispring.core.BeanFactory;

public class MetricsBeanFactory implements BeanFactory {
    private final BeanFactory delegate; // 实际处理请求，是我的匿名内部类，52行
    private long success; // 获取bean成功次数
    private long failure;// 获取bean失败次数

    public MetricsBeanFactory(BeanFactory delegate) {
        this.delegate = delegate;
    }

    // 按照name获取bean对象
    @Override
    public Object getBean(String name) {
        boolean succeeded = false;
        try {
            Object value = delegate.getBean(name);// 委托匿名内部类检查状态和参数，调用raw
            succeeded = true;
            return value;// 返回bean对象
        } finally {
            record(succeeded);
        }
    }

    // 按照type获取bean对象，不需要强制类型转换T已经知道了
    @Override
    public <T> T getBean(Class<T> type) {
        boolean succeeded = false;
        try {
            T value = delegate.getBean(type);
            succeeded = true;
            return value;
        } finally {
            record(succeeded);
        }
    }

    private void record(boolean succeeded) {
        if (succeeded)
            success++;
        else
            failure++;
    }

    // 返回结果 总次数 成功次数 失败次数
    public BeanAccessStats getBeanAccessStats() {
        return new BeanAccessStats(success + failure, success, failure);
    }
}
