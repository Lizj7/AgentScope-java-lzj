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
 * 主智能体受控文件工具：{@code workspace_read_file} —— 按行分页读取主目录文档或子智能体只读产物（支持 PDF 自动文本提取）。
 */
public final class WorkspaceReadFileTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public WorkspaceReadFileTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("workspace_read_file")
                        .description(
                                "Read a file inside the current conversation workspace with line pagination. "
                                        + "Supports sub-agent archived artifacts ('artifact:<artifact_id>' or 'art-...'), "
                                        + "sub-agent output files ('tasks/<task_id>/output/<file>'), and supervisor documents ('supervisor/<file>'). "
                                        + "Automatically extracts text when reading .pdf reports.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "target",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "File path or artifact reference returned by workspace_list_files (e.g. 'artifact:art-...', 'supervisor/汇总报告.md', 'tasks/session-.../output/xxx.pdf')."),
                                                        "start_line",
                                                                Map.of(
                                                                        "type", "integer",
                                                                        "description",
                                                                                "1-based line number to start reading from (default 1)."),
                                                        "line_limit",
                                                                Map.of(
                                                                        "type", "integer",
                                                                        "description",
                                                                                "Maximum number of lines to return (default 200, max 400).")),
                                        "required", List.of("target")))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】按归属与路径越狱校验后分页读取文本或 PDF 提取内容。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            String target = SupervisorToolSupport.str(input, "target");
            Integer startLine = SupervisorToolSupport.intOrNull(input, "start_line");
            Integer lineLimit = SupervisorToolSupport.intOrNull(input, "line_limit");
            Map<String, Object> content =
                    ctx.workspaceService()
                            .readWorkspaceFile(
                                    ctx.operNo(), ctx.conversationId(), target, startLine, lineLimit);
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), content));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "读取工作区文件失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】路径受限于当前对话只读/自有目录，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed workspace file read."));
    }
}
