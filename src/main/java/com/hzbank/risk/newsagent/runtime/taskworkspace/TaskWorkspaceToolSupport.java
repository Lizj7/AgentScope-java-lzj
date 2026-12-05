package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.tool.ToolCallParam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 子智能体任务工作区受控工具共享辅助类。
 */
public final class TaskWorkspaceToolSupport {

    /** 子智能体结构化工作区工具名称全集。 */
    public static final Set<String> ALL_TASK_WORKSPACE_TOOLS =
            Set.of(
                    "task_list_work_files",
                    "task_read_json_page",
                    "task_filter_json",
                    "task_record_screening_decisions",
                    "task_verify_screening_ledger");

    /** 配合原生 LocalFilesystemSpec(SANDBOXED) 仅放行的只读文件检索工具集合（不放行 write_file/edit_file/execute）。 */
    public static final Set<String> NATIVE_READONLY_FS_TOOLS =
            Set.of("read_file", "grep_files", "glob_files", "list_files");

    private TaskWorkspaceToolSupport() {}

    static String str(Map<String, Object> input, String key) {
        if (input == null) {
            return null;
        }
        Object v = input.get(key);
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    static Integer intOrNull(Map<String, Object> input, String key) {
        if (input == null) {
            return null;
        }
        Object v = input.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static List<String> stringList(Map<String, Object> input, String key) {
        if (input == null) {
            return List.of();
        }
        Object v = input.get(key);
        if (!(v instanceof List<?> raw)) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (Object item : raw) {
            if (item != null) {
                String s = String.valueOf(item).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> objectList(Map<String, Object> input, String key) {
        if (input == null) {
            return List.of();
        }
        Object v = input.get(key);
        if (!(v instanceof List<?> raw)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : raw) {
            if (item instanceof Map<?, ?> map) {
                out.add((Map<String, Object>) map);
            }
        }
        return out;
    }

    static ToolResultBlock success(
            ToolCallParam param, String toolName, ObjectMapper mapper, Object payload) {
        try {
            String json = mapper.writeValueAsString(payload);
            return ToolResultBlock.builder()
                    .id(param.getToolUseBlock() != null ? param.getToolUseBlock().getId() : null)
                    .name(toolName)
                    .output(TextBlock.builder().text(json).build())
                    .state(ToolResultState.SUCCESS)
                    .build();
        } catch (Exception e) {
            return error(param, toolName, mapper, "序列化工具结果失败: " + e.getMessage());
        }
    }

    static ToolResultBlock error(
            ToolCallParam param, String toolName, ObjectMapper mapper, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", message == null ? "unknown error" : message);
        String json;
        try {
            json = mapper.writeValueAsString(body);
        } catch (Exception e) {
            json = "{\"error\":\"tool failed\"}";
        }
        return ToolResultBlock.builder()
                .id(param.getToolUseBlock() != null ? param.getToolUseBlock().getId() : null)
                .name(toolName)
                .output(TextBlock.builder().text(json).build())
                .state(ToolResultState.ERROR)
                .build();
    }
}
