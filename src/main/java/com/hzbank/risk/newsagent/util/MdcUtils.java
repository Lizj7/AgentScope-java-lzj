package com.hzbank.risk.newsagent.util;

import cn.hutool.core.map.MapUtil;
import org.slf4j.MDC;

import java.util.Map;

/**
 * 这里利用{@link MDC}的特性传递 traceId 和 spanId，用以解决线程隔离问题
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcUtils {

    public static final String TRACE_ID = "traceId";

    public static final String SPAN_ID = "spanId";

    public static final String OPER_NO = "operNo";
    public static final String CONV_ID = "convId";
    public static final String SESSION_ID = "sessionId";
    public static final String RUN_ID = "runId";
    public static final String JOB_ID = "jobId";

    /** 生成 128 位链路标识。 */
    public static String newTraceId() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /** 生成 64 位执行段标识。 */
    public static String newSpanId() {
        return newTraceId().substring(0, LENGTH);
    }

    /** 在当前作用域内补全追踪标识并同步 B3 键。 */
    public static String ensureTraceIds() {
        if (getTraceId() == null || getTraceId().isBlank()) {
            putTraceId(newTraceId());
        }
        if (getSpanId() == null || getSpanId().isBlank()) {
            putSpanId(newSpanId());
        }
        put("X-B3-TraceId", getTraceId());
        put("X-B3-SpanId", getSpanId());
        return getTraceId();
    }

    private static final int LENGTH = 16;

    /**
     * 获取当前线程的 traceId
     *
     * @return traceId
     */
    public static String getTraceId() {
        return MDC.get(TRACE_ID);
    }

    /**
     * 设置当前线程的 traceId
     *
     * @param traceId traceId
     */
    public static void putTraceId(String traceId) {
        MDC.put(TRACE_ID, traceId);
    }

    /**
     * 获取当前线程的 spanId
     *
     * @return spanId
     */
    public static String getSpanId() {
        return MDC.get(SPAN_ID);
    }

    /**
     * 设置当前线程的 spanId
     *
     * @param spanId spanId
     */
    public static void putSpanId(String spanId) {
        MDC.put(SPAN_ID, spanId);
    }

    /**
     * 设置当前线程参数
     *
     * @param key   key
     * @param value value
     */
    public static void put(String key, String value) {
        MDC.put(key, value);
    }

    /**
     * 删除当前线程的 key
     *
     * @param key key
     */
    public static void remove(String key) {
        MDC.remove(key);
    }

    /**
     * 获取当前线程的 context map
     *
     * @return context map
     */
    public static Map<String, String> getCopyOfContextMap() {
        Map<String, String> copyOfContextMap = MDC.getCopyOfContextMap();
        if (MapUtil.isEmpty(copyOfContextMap)) {
            copyOfContextMap = MapUtil.newHashMap();
        }
        return copyOfContextMap;
    }

    /**
     * 设置当前线程的 context map
     *
     * @param contextMap context map
     */
    public static void setContextMap(Map<String, String> contextMap) {
        if (MapUtil.isNotEmpty(contextMap)) {
            MDC.setContextMap(contextMap);
        } else {
            MDC.clear();
        }
    }

    /**
     * 清理当前的 context map
     */
    public static void clear() {
        MDC.clear();
    }

    /**
     * 判断当前线程是否存在 context map
     *
     * @return boolean
     */
    public static Boolean isContextMapExists() {
        return MapUtil.isNotEmpty(MDC.getCopyOfContextMap());
    }

    /**
     * 根据 traceId 和 spanId 生成 traceparent
     * <p>
     * 64 位 B3 标识按 W3C 约定左侧补零，避免切换 span 时改变链路标识。
     * @param traceId traceId
     * @param spanId  spanId
     * @return traceparent
     */
    public static String getTraceparent(String traceId, String spanId) {
        String padded = traceId.length() == LENGTH ? "0000000000000000" + traceId : traceId;
        return "00-" + padded + "-" + spanId + "-01";
    }
}
