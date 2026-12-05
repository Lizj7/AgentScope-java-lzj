package com.hzbank.risk.newsagent.handler.pool;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.thread.ThreadFactoryBuilder;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class ThreadPoolTest {

    private static final int CORE_POOL_SIZE = 1;

    private static final long KEEP_ALIVE_TIME = 100;

    private static final int CAPACITY = 500;

    /**
     * 初始化线程池
     */
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(
            CORE_POOL_SIZE,
            Runtime.getRuntime().availableProcessors(),
            KEEP_ALIVE_TIME,
            TimeUnit.MILLISECONDS,
            CollUtil.newBlockingQueue(CAPACITY, Boolean.FALSE),
            new ThreadFactoryBuilder().setNamePrefix("thread-pool-test-").build()
    );

    public static void shutdown() {
        try {
            log.info("关闭 ThreadPoolTest.EXECUTOR 线程池开始！");
            ThreadPoolTest.EXECUTOR.shutdown();
            log.info("关闭 ThreadPoolTest.EXECUTOR 线程池结束！");
        } catch (Exception e) {
            log.error("关闭 ThreadPoolTest.EXECUTOR 线程池失败！", e);
        }
    }

    /**
     * 异步执行单个任务
     *
     * @param runnable runnable
     */
    public static void execute(Runnable runnable) {
        EXECUTOR.execute(runnable);
    }

    /**
     * 异步执行多个任务
     *
     * @param runnables runnables
     */
    public static void execute(List<Runnable> runnables) {
        runnables.forEach(EXECUTOR::execute);
    }

    /**
     * 异步执行单个任务
     *
     * @param callable callable
     */
    public static <V> Future<V> submit(Callable<V> callable) {
        return EXECUTOR.submit(callable);
    }

    /**
     * 异步执行多个任务
     *
     * @param callables callables
     */
    public static <V> List<Future<V>> submit(List<Callable<V>> callables) {
        return callables.stream().map(EXECUTOR::submit).collect(Collectors.toList());
    }

}
