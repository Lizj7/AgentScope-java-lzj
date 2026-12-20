package com.hzbank.risk.newsagent.runtime.async;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.Map;

/** 只由 SDK 触发外部执行事件，不在模型线程内执行作业。 */
public final class AsyncServiceTool extends ToolBase {

    /** 从处理器取得模型可见契约。 */
    public AsyncServiceTool(AsyncServiceJobHandler handler) {
        super(ToolBase.builder().name(handler.toolName()).description(handler.description())
                .inputSchema(handler.inputSchema()).readOnly(false).concurrencySafe(false).externalTool(true));
    }

    /** 【响应式工具回调】禁止绕过外部检查点。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        return Mono.just(ToolResultBlock.error("External execution required")
                .withIdAndName(parameter.getToolUseBlock().getId(), getName()));
    }

    /** 【响应式权限回调】工具已按当前工作流白名单装配。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(Map<String, Object> input, PermissionContextState state) {
        return Mono.just(PermissionDecision.allow("Workflow declared external tool"));
    }
}
