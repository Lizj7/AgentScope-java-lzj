package com.hzbank.risk.newsagent.runtime;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.Map;

/** RequestHumanInputTool 类型，封装当前模块的数据与行为。 */
public final class RequestHumanInputTool extends ToolBase {

    /** 创建业务对象并返回处理结果。 */
    public RequestHumanInputTool() {
        super(
                ToolBase.builder()
                        .name("RequestHumanInput")
                        .description(
                                "Pause for a versioned customer-relation review. Use only schema"
                                    + " fields. Each subject_candidates/related_companies item uses"
                                    + " customer_code, customer_name, candidate_type and"
                                    + " description; map enterprise names to customer_name.")
                        .inputSchema(HumanInteractionContractService.requestToolInputSchema())
                        .readOnly(false)
                        .concurrencySafe(false)
                        .externalTool(true));
    }

    /** 【响应式异步工具调用 | 返回 Mono】人工检查点属外部挂起工具，直接返回需平台接管提示。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        return Mono.just(
                ToolResultBlock.error("Human input must be executed by the platform")
                        .withIdAndName(parameter.getToolUseBlock().getId(), getName()));
    }

    /** 【响应式异步权限校验 | 返回 Mono】人工复核为显式配置的工作流检查点，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(
                PermissionDecision.allow(
                        "Human review is an explicitly configured workflow checkpoint."));
    }
}
