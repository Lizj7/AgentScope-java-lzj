package com.hzbank.risk.newsagent.util;

/**
 * LLM 调用链中的会话 ID 上下文，基于 ThreadLocal 传递。
 * <p>
 * 用途：在模型调用前由上层入口（ChatService / AgentScopeRuntime / ChatController）设置当前
 * sessionId（agent 路径为 taskSessionId，普通问答为 conversationId），
 * GeneralChatModel.call() 读取后注入到 LLM HTTP 请求头 x-session-id 中。
 */
public final class LlmSessionContext {

    private static final ThreadLocal<String> SESSION_ID = new ThreadLocal<>();

    private LlmSessionContext() {}

    public static void set(String sessionId) {
        SESSION_ID.set(sessionId);
    }

    public static String get() {
        return SESSION_ID.get();
    }

    public static void clear() {
        SESSION_ID.remove();
    }
}
