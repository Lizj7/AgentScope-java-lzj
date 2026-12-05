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
 * 主智能体受控文件工具：{@code workspace_edit_file} —— 对主智能体专属目录 {@code supervisor/} 下的文档执行精确局部文本替换。
 */
public final class WorkspaceEditFileTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public WorkspaceEditFileTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("workspace_edit_file")
                        .description(
                                "Perform an exact-match surgical text replacement on an existing file inside 'supervisor/'. "
                                        + "old_text must match uniquely in the file. Read the file first with workspace_read_file if unsure.")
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
                                                        "old_text",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Exact existing text block to replace (must occur exactly once)."),
                                                        "new_text",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Replacement text block.")),
                                        "required", List.of("file_path", "old_text", "new_text")))
                        .readOnly(false)
                        .concurrencySafe(false));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】对 supervisor/ 目录文档执行原子精确替换并刷新镜像归档。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            String filePath = SupervisorToolSupport.str(input, "file_path");
            String oldText = input == null || input.get("old_text") == null ? "" : String.valueOf(input.get("old_text"));
            String newText = input == null || input.get("new_text") == null ? "" : String.valueOf(input.get("new_text"));
            Map<String, Object> edited =
                    ctx.workspaceService()
                            .editSupervisorFile(ctx.operNo(), ctx.conversationId(), filePath, oldText, newText);
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), edited));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "编辑主智能体文档失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】受路径沙箱锁定在 supervisor/ 目录内，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed edit inside supervisor/ directory."));
    }
}
