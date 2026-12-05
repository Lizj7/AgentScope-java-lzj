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
 * 子智能体任务工作区受控工具：{@code task_record_screening_decisions} —— 记录逐页排查判定并自动按优先级去重。
 */
public final class TaskRecordScreeningDecisionsTool extends ToolBase {

    private final Path taskWorkDir;
    private final TaskWorkspaceDataService dataService;
    private final ObjectMapper objectMapper;

    public TaskRecordScreeningDecisionsTool(
            Path taskWorkDir, TaskWorkspaceDataService dataService, ObjectMapper objectMapper) {
        super(
                ToolBase.builder()
                        .name("task_record_screening_decisions")
                        .description(
                                "Persist item-by-item screening decisions ('retain' or 'exclude') into the task's deterministic ledger. "
                                        + "Automatically deduplicates by id with priority '直接 > 间接 > 传导' and reports remaining uncovered records.")
                        .inputSchema(buildSchema())
                        .readOnly(false)
                        .concurrencySafe(false));
        this.taskWorkDir = taskWorkDir;
        this.dataService = dataService;
        this.objectMapper = objectMapper;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Object> decisionItemProps = new LinkedHashMap<>();
        decisionItemProps.put("id", Map.of("type", "string", "description", "Unique entity ID (e.g. custNo). Required."));
        decisionItemProps.put("decision", Map.of("type", "string", "description", "'retain' or 'exclude'. Required."));
        decisionItemProps.put("conduction_type", Map.of("type", "string", "description", "Required when decision='retain': '直接', '间接', or '传导'."));
        decisionItemProps.put("reason", Map.of("type", "string", "description", "Concise factual basis for retaining or excluding."));
        decisionItemProps.put("cust_name", Map.of("type", "string", "description", "Optional customer name."));
        decisionItemProps.put("industry_agg", Map.of("type", "string", "description", "Optional industry_agg value."));

        Map<String, Object> props = new LinkedHashMap<>();
        props.put("ledger_name", Map.of("type", "string", "description", "Ledger name (default 'screening_ledger')."));
        props.put("source_file_ref", Map.of("type", "string", "description", "Optional source JSON file_ref to track coverage against."));
        props.put("array_path", Map.of("type", "string", "description", "Optional array_path in source_file_ref."));
        props.put("id_field", Map.of("type", "string", "description", "ID field name in source_file_ref (default 'custNo')."));
        props.put(
                "decisions",
                Map.of(
                        "type", "array",
                        "description", "List of item decisions for the current page/batch.",
                        "items", Map.of("type", "object", "properties", decisionItemProps, "required", List.of("id", "decision"))));
        return Map.of("type", "object", "properties", props, "required", List.of("decisions"));
    }

    /** 【响应式异步工具调用 | 返回 Mono】记录一批逐条判定结果至任务台账。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            Map<String, Object> result =
                    dataService.recordScreeningDecisions(
                            taskWorkDir,
                            TaskWorkspaceToolSupport.str(input, "ledger_name"),
                            TaskWorkspaceToolSupport.str(input, "source_file_ref"),
                            TaskWorkspaceToolSupport.str(input, "array_path"),
                            TaskWorkspaceToolSupport.str(input, "id_field"),
                            TaskWorkspaceToolSupport.objectList(input, "decisions"));
            return Mono.just(
                    TaskWorkspaceToolSupport.success(parameter, getName(), objectMapper, result));
        } catch (Exception e) {
            return Mono.just(
                    TaskWorkspaceToolSupport.error(
                            parameter, getName(), objectMapper, "写入排查台账失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】仅限写入当前任务 work/ledgers/ 目录，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed task screening ledger write."));
    }
}
