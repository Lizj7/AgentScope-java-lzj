package com.hzbank.risk.newsagent.util;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.time.Duration;

/** 仅在当前副本短期关联 HTTP 与队列。跨副本靠会话、运行与作业标识串联。 */
public final class SessionTraceCache {
    private static final Cache<String, String> ORIGINS = Caffeine.newBuilder()
            .maximumSize(20000).expireAfterWrite(Duration.ofHours(2)).build();

    /** 工具类禁止实例化。 */
    private SessionTraceCache() {
    }

    /** 由源请求在提交任务前记录，重试时更新。 */
    public static void remember(String sessionId) {
        String trace = MdcUtils.getTraceId();
        if (sessionId != null && trace != null && !trace.isBlank()) {
            ORIGINS.put(sessionId, trace);
        }
    }

    /** 未命中时为本机认领的任务生成新链路，禁止使用上一笔任务的 MDC。 */
    public static String resolve(String sessionId) {
        return sessionId == null ? MdcUtils.newTraceId() : ORIGINS.get(sessionId, key -> MdcUtils.newTraceId());
    }
}
