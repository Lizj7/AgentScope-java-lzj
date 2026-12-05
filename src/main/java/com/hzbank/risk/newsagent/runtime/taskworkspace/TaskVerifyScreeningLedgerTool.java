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
 * 子智能体任务工作区受控工具：{@code task_verify_screening_ledger} —— 核对台账是否 100% 覆盖源文件全部候选 ID 并输出排序后的最终保留清单。
 */
public final class TaskVerifyScreeningLedgerTool extends ToolBase {

    private final Path taskWorkDir;
    private final TaskWorkspaceDataService dataService;
    private final ObjectMapper objectMapper;

    public TaskVerifyScreeningLedgerTool(
            Path taskWorkDir, TaskWorkspaceDataService dataService, ObjectMapper objectMapper) {
        super(
                ToolBase.builder()
                        .name("task_verify_screening_ledger")
                        .description(
                                "Verify 100% screening coverage of a source JSON file against the task ledger and return "
                                        + "the complete, deduplicated, deterministically sorted list of retained customers (and any missing_ids if incomplete).")
                        .inputSchema(buildSchema())
                        .readOnly(true)
                        .concurrencySafe(true));
        this.taskWorkDir = taskWorkDir;
        this.dataService = dataService;
        this.objectMapper = objectMapper;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("ledger_name", Map.of("type", "string", "description", "Ledger name (default 'screening_ledger')."));
        props.put("source_file_ref", Map.of("type", "string", "description", "Optional source JSON file_ref to verify 100% ID coverage."));
        props.put("array_path", Map.of("type", "string", "description", "Optional array_path inside source_file_ref."));
        props.put("id_field", Map.of("type", "string", "description", "ID field name in source_file_ref (default 'custNo')."));
        return Map.of("type", "object", "properties", props, "required", List.of());
    }

    /** 【响应式异步工具调用 | 返回 Mono】核对台账覆盖率并返回确定性排序的保留清单。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            Map<String, Object> result =
                    dataService.verifyScreeningLedger(
                            taskWorkDir,
                            TaskWorkspaceToolSupport.str(input, "ledger_name"),
                            TaskWorkspaceToolSupport.str(input, "source_file_ref"),
                            TaskWorkspaceToolSupport.str(input, "array_path"),
                            TaskWorkspaceToolSupport.str(input, "id_field"));
            return Mono.just(
                    TaskWorkspaceToolSupport.success(parameter, getName(), objectMapper, result));
        } catch (Exception e) {
            return Mono.just(
                    TaskWorkspaceToolSupport.error(
                            parameter, getName(), objectMapper, "核对排查台账失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】只读核对当前任务台账，放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Path-jailed task screening ledger verification."));
    }
}
