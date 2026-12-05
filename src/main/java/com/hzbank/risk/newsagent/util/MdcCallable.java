package com.hzbank.risk.newsagent.util;

import java.util.Map;
import java.util.concurrent.Callable;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcCallable<V> implements Callable<V> {

    private final Callable<V> callable;

    private final Map<String, String> contextMap;

    private MdcCallable(MdcCallableBuilder<V> mdcCallableBuilder) {
        this.callable = mdcCallableBuilder.callable;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    public static class MdcCallableBuilder<V> {

        private Callable<V> callable;

        public MdcCallableBuilder<V> callable(Callable<V> callable) {
            this.callable = callable;
            return this;
        }

        public MdcCallable<V> build() {
            return new MdcCallable<>(this);
        }

    }

    public static <V> MdcCallable.MdcCallableBuilder<V> builder() {
        return new MdcCallable.MdcCallableBuilder<>();
    }

    @Override
    public V call() throws Exception {
        try {
            // 子线程设置父线程的上下文
            MdcUtils.setContextMap(contextMap);
            return callable.call();
        } finally {
            // 清空子线程的上下文，防止内存溢出
            MdcUtils.clear();
        }
    }

}
