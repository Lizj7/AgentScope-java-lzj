package com.hzbank.risk.newsagent.runtime.async;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/** 由 Spring 收集的外部作业处理器。 */
public interface AsyncServiceJobHandler {
    /** 与编排声明一致的工具名。 */
    String toolName();

    /** 【异步执行 | asyncServiceJobExecutor】处理一次认领，重试使用相同请求和作业 ID。 */
    AsyncJobOutcome execute(AsyncJobContext ctx, JsonNode request) throws Exception;

    /** 提供给模型的工具说明。 */
    default String description() {
        return toolName();
    }

    /** 提供给模型的参数定义。 */
    default Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of());
    }

    /** 恢复后仍需脚本执行的处理器可按阶段保留沙箱。 */
    default boolean requiresSandboxOnResume(String currentStage) {
        return false;
    }
}
