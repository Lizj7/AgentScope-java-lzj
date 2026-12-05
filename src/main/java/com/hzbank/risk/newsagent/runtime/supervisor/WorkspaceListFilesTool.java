package com.hzbank.risk.newsagent.runtime.supervisor;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 主智能体受控文件工具：{@code workspace_list_files} —— 列出当前对话工作区下的主目录文档、归档产物与子任务 output 文件。
 */
public final class WorkspaceListFilesTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public WorkspaceListFilesTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("workspace_list_files")
                        .description(
                                "List all files accessible in the current conversation workspace: writable supervisor/ documents, read-only archived sub-agent artifacts (PDF reports & analysis logs), and read-only task output files.")
                        .inputSchema(Map.of("type", "object", "properties", Map.of(), "required", List.of()))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】受路径约束列出当前对话工作区内的文件与产物清单。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> listing =
                    ctx.workspaceService().listWorkspaceFiles(ctx.operNo(), ctx.conversationId());
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), listing));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "列出工作区文件失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】路径受限于当前对话工作区，只读放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed read-only workspace listing."));
    }
}
