package com.hzbank.risk.newsagent.util;

import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import org.slf4j.MDC;

import java.util.Map;

/**
 * 这里利用{@link MDC}的特性传递 traceId 和 spanId，用以解决线程隔离问题
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcUtils {

    private final static String TRACE_ID = "traceId";

    private final static String SPAN_ID = "spanId";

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
        MDC.remove(SPAN_ID);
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
     * traceId存在两种情况，16位或32位，故两种拼接形式
     * traceparent = "00-".concat(traceId).concat(spanId).concat("-").concat(spanId).concat("-01");
     * traceparent = "00-".concat(traceId).concat("-").concat(spanId).concat("-01");
     * traceparent: 00-e19410db69f3dd07362b56a9aabe80f9-dc3f5c22e64f6e82-01
     * 00是版本号
     * 01是采样率100%
     *
     * @param traceId traceId
     * @param spanId  spanId
     * @return traceparent
     */
    public static String getTraceparent(String traceId, String spanId) {
        String traceparent;
        if (traceId.length() == LENGTH) {
            traceparent = "00-".concat(traceId).concat(spanId).concat(CommonConstant.HYPHEN).concat(spanId)
                    .concat("-01");
        } else {
            traceparent = "00-".concat(traceId).concat(CommonConstant.HYPHEN).concat(spanId).concat("-01");
        }
        return traceparent;
    }

}
