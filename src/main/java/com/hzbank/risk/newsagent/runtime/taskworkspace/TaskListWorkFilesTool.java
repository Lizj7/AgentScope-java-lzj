package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 子智能体任务工作区受控工具：{@code task_list_work_files} —— 列出当前任务落盘的工具结果 JSON 与排查台账文件。
 */
public final class TaskListWorkFilesTool extends ToolBase {

    private final Path taskWorkDir;
    private final TaskWorkspaceDataService dataService;
    private final ObjectMapper objectMapper;

    public TaskListWorkFilesTool(
            Path taskWorkDir, TaskWorkspaceDataService dataService, ObjectMapper objectMapper) {
        super(
                ToolBase.builder()
                        .name("task_list_work_files")
                        .description(
                                "List all offloaded tool result JSON files (under tool_results/) and "
                                        + "screening ledger files (under ledgers/) in the current task's isolated work directory.")
                        .inputSchema(Map.of("type", "object", "properties", Map.of(), "required", List.of()))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.taskWorkDir = taskWorkDir;
        this.dataService = dataService;
        this.objectMapper = objectMapper;
    }

    /** 【响应式异步工具调用 | 返回 Mono】列出当前任务 work/ 下的落盘文件清单。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            return Mono.just(
                    TaskWorkspaceToolSupport.success(
                            parameter, getName(), objectMapper, dataService.listWorkFiles(taskWorkDir)));
        } catch (Exception e) {
            return Mono.just(
                    TaskWorkspaceToolSupport.error(
                            parameter, getName(), objectMapper, "列出任务工作区文件失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】路径锁定在当前任务 work/ 内，只读放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed task work directory list."));
    }
}
