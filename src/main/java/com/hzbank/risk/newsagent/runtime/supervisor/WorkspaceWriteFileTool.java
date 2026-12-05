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
 * 主智能体受控文件工具：{@code workspace_write_file} —— 仅允许在主智能体专属目录 {@code supervisor/} 下创建或覆盖写入汇总/修订文档。
 */
public final class WorkspaceWriteFileTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public WorkspaceWriteFileTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("workspace_write_file")
                        .description(
                                "Create or overwrite a document inside the supervisor's own writable directory ('supervisor/<file_path>'), such as a cross-task summary or comparison report. "
                                        + "Sub-agent archived artifacts are strictly read-only and cannot be overwritten; write derived reports under supervisor/ instead.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "file_path",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Relative file path under supervisor/ (e.g. '多事件风险对比总结.md')."),
                                                        "content",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Full UTF-8 text/Markdown content to write.")),
                                        "required", List.of("file_path", "content")))
                        .readOnly(false)
                        .concurrencySafe(false));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】原子写入 supervisor/ 目录并镜像登记至归档产物表。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            String filePath = SupervisorToolSupport.str(input, "file_path");
            String content = input == null || input.get("content") == null ? "" : String.valueOf(input.get("content"));
            Map<String, Object> written =
                    ctx.workspaceService()
                            .writeSupervisorFile(ctx.operNo(), ctx.conversationId(), filePath, content);
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), written));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "写入主智能体文档失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】受路径沙箱锁定在 supervisor/ 目录内，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed write inside supervisor/ directory."));
    }
}
