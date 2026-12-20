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

    /** 构造时捕获提交者上下文。 */
    private MdcCallable(MdcCallableBuilder<V> mdcCallableBuilder) {
        this.callable = mdcCallableBuilder.callable;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    /** 带上下文的任务构造器。 */
    public static class MdcCallableBuilder<V> {

        private Callable<V> callable;

        /** 绑定待执行任务。 */
        public MdcCallableBuilder<V> callable(Callable<V> callable) {
            this.callable = callable;
            return this;
        }

        /** 捕获当前线程快照并生成包装任务。 */
        public MdcCallable<V> build() {
            return new MdcCallable<>(this);
        }

    }

    /** 创建任务构造器。 */
    public static <V> MdcCallable.MdcCallableBuilder<V> builder() {
        return new MdcCallable.MdcCallableBuilder<>();
    }

    /** 异步执行期间应用提交者快照，退出时还原。 */
    @Override
    public V call() throws Exception {
        try (MdcScope ignored = MdcScope.withSnapshot(contextMap)) {
            return callable.call();
        }
    }

}
