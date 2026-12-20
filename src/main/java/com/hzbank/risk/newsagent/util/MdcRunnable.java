package com.hzbank.risk.newsagent.util;

import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcRunnable implements Runnable {

    private final Runnable runnable;

    private final Map<String, String> contextMap;

    /** 构造时捕获提交者上下文。 */
    private MdcRunnable(MdcRunnableBuilder mdcRunnableBuilder) {
        this.runnable = mdcRunnableBuilder.runnable;
        // 获取父线程的上下文
        this.contextMap = MdcUtils.getCopyOfContextMap();
    }

    /** 带上下文的任务构造器。 */
    public static class MdcRunnableBuilder {

        private Runnable runnable;

        /** 绑定待执行任务。 */
        public MdcRunnableBuilder runnable(Runnable runnable) {
            this.runnable = runnable;
            return this;
        }

        /** 捕获当前线程快照并生成包装任务。 */
        public MdcRunnable build() {
            return new MdcRunnable(this);
        }

    }

    /** 创建任务构造器。 */
    public static MdcRunnable.MdcRunnableBuilder builder() {
        return new MdcRunnable.MdcRunnableBuilder();
    }

    /** 异步执行期间应用提交者快照，退出时还原。 */
    @Override
    public void run() {
        try (MdcScope ignored = MdcScope.withSnapshot(contextMap)) {
            runnable.run();
        }
    }

}
