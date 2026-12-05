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

    private MdcSupplier(MdcSupplierBuilder<T> mdcSupplierBuilder) {
        this.supplier = mdcSupplierBuilder.supplier;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    public static class MdcSupplierBuilder<T> {

        private Supplier<T> supplier;

        public MdcSupplierBuilder<T> supplier(Supplier<T> supplier) {
            this.supplier = supplier;
            return this;
        }

        public MdcSupplier<T> build() {
            return new MdcSupplier<>(this);
        }

    }

    public static <T> MdcSupplier.MdcSupplierBuilder<T> builder() {
        return new MdcSupplier.MdcSupplierBuilder<>();
    }

    @Override
    public T get() {
        try {
            // 子线程设置父线程的上下文
            MdcUtils.setContextMap(contextMap);
            return supplier.get();
        } finally {
            // 清空子线程的上下文，防止内存溢出
            MdcUtils.clear();
        }
    }

}
