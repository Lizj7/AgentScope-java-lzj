package com.agentscope.platform.api;

/** HealthResponse 类型，封装当前模块的数据与行为。 */
public record HealthResponse(
        String status,
        String database,
        boolean deepseekConfigured,
        boolean modelConfigured,
        String defaultModel,
        String modelFormat) {

    /** 创建业务对象并返回处理结果。 */
    public HealthResponse(String status, String database, boolean deepseekConfigured) {
        this(status, database, deepseekConfigured, deepseekConfigured, "deepseek-chat", "deepseek");
    }
}
