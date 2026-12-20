package com.hzbank.risk.newsagent.util;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcThreadPoolExecutor extends ThreadPoolExecutor {

    /** 按给定容量和队列创建线程池。 */
    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue);
    }

    /** 使用指定线程工厂。 */
    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue, ThreadFactory threadFactory) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory);
    }

    /** 使用指定线程工厂及拒绝策略。 */
    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue, ThreadFactory threadFactory,
                                 RejectedExecutionHandler handler) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory, handler);
    }

    /** 异步提交时统一捕获一次快照，覆盖 submit 路径。 */
    @Override
    public void execute(@NotNull Runnable runnable) {
        super.execute(MdcRunnable.builder().runnable(runnable).build());
    }
}
