package com.hzbank.risk.newsagent.runtime.supervisor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.tool.ToolCallParam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 主智能体受控工具公共辅助方法（JSON 序列化与参数安全解析）。 */
public final class SupervisorToolSupport {

    private SupervisorToolSupport() {}

    public static ToolResultBlock success(
            ToolCallParam param, String toolName, ObjectMapper mapper, Object payload) {
        return ToolResultBlock.builder()
                .id(param.getToolUseBlock().getId())
                .name(toolName)
                .output(TextBlock.builder().text(toJson(mapper, payload)).build())
                .state(ToolResultState.SUCCESS)
                .build();
    }

    public static ToolResultBlock error(
            ToolCallParam param, String toolName, ObjectMapper mapper, String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message == null ? "工具执行失败" : message);
        return ToolResultBlock.builder()
                .id(param.getToolUseBlock().getId())
                .name(toolName)
                .output(TextBlock.builder().text(toJson(mapper, payload)).build())
                .state(ToolResultState.ERROR)
                .build();
    }

    public static String str(Map<String, Object> input, String key) {
        if (input == null) {
            return "";
        }
        Object val = input.get(key);
        return val == null ? "" : String.valueOf(val).trim();
    }

    public static Integer intOrNull(Map<String, Object> input, String key) {
        if (input == null || input.get(key) == null) {
            return null;
        }
        Object val = input.get(key);
        if (val instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(val).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static List<String> stringList(Map<String, Object> input, String key) {
        if (input == null || input.get(key) == null) {
            return List.of();
        }
        Object val = input.get(key);
        List<String> out = new ArrayList<>();
        if (val instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    out.add(String.valueOf(item).trim());
                }
            }
        } else if (val instanceof String s && !s.isBlank()) {
            out.add(s.trim());
        }
        return out;
    }

    private static String toJson(ObjectMapper mapper, Object payload) {
        try {
            return mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return "{\"error\":\"JSON 序列化失败\"}";
        }
    }
}
