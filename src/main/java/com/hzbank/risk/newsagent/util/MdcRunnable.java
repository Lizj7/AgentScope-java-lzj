package com.hzbank.risk.newsagent.util;

import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcRunnable implements Runnable {

    private final Runnable runnable;

    private final Map<String, String> contextMap;

    private MdcRunnable(MdcRunnableBuilder mdcRunnableBuilder) {
        this.runnable = mdcRunnableBuilder.runnable;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    public static class MdcRunnableBuilder {

        private Runnable runnable;

        public MdcRunnableBuilder runnable(Runnable runnable) {
            this.runnable = runnable;
            return this;
        }

        public MdcRunnable build() {
            return new MdcRunnable(this);
        }

    }

    public static MdcRunnable.MdcRunnableBuilder builder() {
        return new MdcRunnable.MdcRunnableBuilder();
    }

    @Override
    public void run() {
        try {
            // 子线程设置父线程的上下文
            MdcUtils.setContextMap(contextMap);
            runnable.run();
        } finally {
            // 清空子线程的上下文，防止内存溢出
            MdcUtils.clear();
        }
    }

}
