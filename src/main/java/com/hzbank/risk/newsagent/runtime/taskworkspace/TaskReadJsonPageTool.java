package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 子智能体任务工作区受控工具：{@code task_read_json_page} —— 按记录条数确定性分页读取落盘 JSON 数组。
 */
public final class TaskReadJsonPageTool extends ToolBase {

    private final Path taskWorkDir;
    private final TaskWorkspaceDataService dataService;
    private final ObjectMapper objectMapper;

    public TaskReadJsonPageTool(
            Path taskWorkDir, TaskWorkspaceDataService dataService, ObjectMapper objectMapper) {
        super(
                ToolBase.builder()
                        .name("task_read_json_page")
                        .description(
                                "Read a deterministic page of items from an offloaded JSON file in the current task's work directory. "
                                        + "Use this to iterate exhaustively over large tool results (offset=0, 25, 50, ... until has_more=false).")
                        .inputSchema(buildSchema())
                        .readOnly(true)
                        .concurrencySafe(true));
        this.taskWorkDir = taskWorkDir;
        this.dataService = dataService;
        this.objectMapper = objectMapper;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put(
                "file_ref",
                Map.of(
                        "type", "string",
                        "description", "Relative path under work/, e.g. 'tool_results/001_search_risk_profile_by_industry_xxx.json'."));
        props.put(
                "array_path",
                Map.of(
                        "type", "string",
                        "description", "Dot-separated path to the JSON array (e.g. 'result', 'result.nodes'). Optional; auto-detects the largest array if omitted."));
        props.put(
                "offset",
                Map.of(
                        "type", "integer",
                        "description", "0-based start index (default 0)."));
        props.put(
                "limit",
                Map.of(
                        "type", "integer",
                        "description", "Number of records per page (default 25, max 50)."));
        return Map.of("type", "object", "properties", props, "required", List.of("file_ref"));
    }

    /** 【响应式异步工具调用 | 返回 Mono】按偏移与页大小分页读取落盘 JSON 数组。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            String fileRef = TaskWorkspaceToolSupport.str(input, "file_ref");
            String arrayPath = TaskWorkspaceToolSupport.str(input, "array_path");
            Integer offset = TaskWorkspaceToolSupport.intOrNull(input, "offset");
            Integer limit = TaskWorkspaceToolSupport.intOrNull(input, "limit");
            Map<String, Object> page =
                    dataService.readJsonPage(taskWorkDir, fileRef, arrayPath, offset, limit);
            return Mono.just(
                    TaskWorkspaceToolSupport.success(parameter, getName(), objectMapper, page));
        } catch (Exception e) {
            return Mono.just(
                    TaskWorkspaceToolSupport.error(
                            parameter, getName(), objectMapper, "分页读取 JSON 失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】路径锁定在当前任务 work/ 内，只读放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed task JSON pagination read."));
    }
}
