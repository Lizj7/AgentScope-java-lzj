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
 * 子智能体任务工作区受控工具：{@code task_filter_json} —— 在 Java 侧对落盘 JSON 数组执行确定性关键词过滤。
 */
public final class TaskFilterJsonTool extends ToolBase {

    private final Path taskWorkDir;
    private final TaskWorkspaceDataService dataService;
    private final ObjectMapper objectMapper;

    public TaskFilterJsonTool(
            Path taskWorkDir, TaskWorkspaceDataService dataService, ObjectMapper objectMapper) {
        super(
                ToolBase.builder()
                        .name("task_filter_json")
                        .description(
                                "Deterministically filter an offloaded JSON array in Java by include/exclude keywords "
                                        + "on specified fields (e.g. ['industryAgg', 'custName']), returning exact matched/excluded counts "
                                        + "and optionally saving the filtered dataset under tool_results/.")
                        .inputSchema(buildSchema())
                        .readOnly(false)
                        .concurrencySafe(false));
        this.taskWorkDir = taskWorkDir;
        this.dataService = dataService;
        this.objectMapper = objectMapper;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put(
                "file_ref",
                Map.of("type", "string", "description", "Relative path under work/, e.g. 'tool_results/001_xxx.json'."));
        props.put(
                "array_path",
                Map.of("type", "string", "description", "Optional dot-separated path to the JSON array."));
        props.put(
                "fields",
                Map.of(
                        "type", "array",
                        "items", Map.of("type", "string"),
                        "description", "Field names to inspect (e.g. ['industryAgg', 'custName']). Empty inspects all fields."));
        props.put(
                "include_keywords",
                Map.of(
                        "type", "array",
                        "items", Map.of("type", "string"),
                        "description", "Keep records matching ANY of these case-insensitive substrings."));
        props.put(
                "exclude_keywords",
                Map.of(
                        "type", "array",
                        "items", Map.of("type", "string"),
                        "description", "Exclude records matching ANY of these case-insensitive substrings."));
        props.put(
                "save_as",
                Map.of(
                        "type", "string",
                        "description", "Optional file name to save matched & excluded arrays under tool_results/ (e.g. 'filtered_real_estate.json')."));
        return Map.of("type", "object", "properties", props, "required", List.of("file_ref"));
    }

    /** 【响应式异步工具调用 | 返回 Mono】执行确定性字段关键词筛选并可选落盘。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            Map<String, Object> result =
                    dataService.filterJson(
                            taskWorkDir,
                            TaskWorkspaceToolSupport.str(input, "file_ref"),
                            TaskWorkspaceToolSupport.str(input, "array_path"),
                            TaskWorkspaceToolSupport.stringList(input, "fields"),
                            TaskWorkspaceToolSupport.stringList(input, "include_keywords"),
                            TaskWorkspaceToolSupport.stringList(input, "exclude_keywords"),
                            TaskWorkspaceToolSupport.str(input, "save_as"));
            return Mono.just(
                    TaskWorkspaceToolSupport.success(parameter, getName(), objectMapper, result));
        } catch (Exception e) {
            return Mono.just(
                    TaskWorkspaceToolSupport.error(
                            parameter, getName(), objectMapper, "过滤 JSON 失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】仅限在当前任务 work/tool_results/ 内写入派生筛选文件，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed deterministic JSON filter."));
    }
}
