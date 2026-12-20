package com.hzbank.risk.newsagent.util;

import java.util.Map;
import java.util.function.Supplier;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcSupplier<T> implements Supplier<T> {

    private final Supplier<T> supplier;

    private final Map<String, String> contextMap;

    /** 构造时捕获提交者上下文。 */
    private MdcSupplier(MdcSupplierBuilder<T> mdcSupplierBuilder) {
        this.supplier = mdcSupplierBuilder.supplier;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    /** 带上下文的任务构造器。 */
    public static class MdcSupplierBuilder<T> {

        private Supplier<T> supplier;

        /** 绑定待执行任务。 */
        public MdcSupplierBuilder<T> supplier(Supplier<T> supplier) {
            this.supplier = supplier;
            return this;
        }

        /** 捕获当前线程快照并生成包装任务。 */
        public MdcSupplier<T> build() {
            return new MdcSupplier<>(this);
        }

    }

    /** 创建任务构造器。 */
    public static <T> MdcSupplier.MdcSupplierBuilder<T> builder() {
        return new MdcSupplier.MdcSupplierBuilder<>();
    }

    /** 异步执行期间应用提交者快照，退出时还原。 */
    @Override
    public T get() {
        try (MdcScope ignored = MdcScope.withSnapshot(contextMap)) {
            return supplier.get();
        }
    }

}
