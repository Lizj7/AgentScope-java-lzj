package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 从本会话 SDK 消息配对得到的已发布产物。文件元数据仅采信成功回执。 */
record StagePublication(String id, String stage, Map<String, Object> input,
        String artifactFileRef, String artifactSha256) {

    /** 旧回执只有原始工具入参。 */
    StagePublication(String id, String stage, Map<String, Object> input) {
        this(id, stage, input, "", "");
    }

    /** 按工具调用 ID 配对。仅采信平台发布回执，不能把 SDK SUCCESS 等同于业务接受。 */
    static List<StagePublication> accepted(List<Msg> messages, ObjectMapper mapper) {
        List<StagePublication> results = new ArrayList<>();
        Map<String, ToolUseBlock> pending = new LinkedHashMap<>();
        for (Msg msg : messages) {
            if (msg.getRole() == MsgRole.ASSISTANT) {
                pending.clear();
                for (ToolUseBlock call : msg.getContentBlocks(ToolUseBlock.class)) {
                    if ("PublishStageResult".equals(call.getName())) {
                        pending.put(call.getId(), call);
                    }
                }
            } else if (msg.getRole() == MsgRole.TOOL && !pending.isEmpty()) {
                for (ToolResultBlock result : msg.getContentBlocks(ToolResultBlock.class)) {
                    ToolUseBlock call = pending.remove(result.getId());
                    if (call == null || !call.getName().equals(result.getName())) {
                        continue;
                    }
                    JsonNode receipt = acceptedReceipt(result, mapper);
                    String id = receipt.path("stage_result_id").asText("");
                    String stage = receipt.path("stage_code").asText("");
                    if (!id.isBlank() && !stage.isBlank() && call.getInput() != null
                            && call.getInput().containsKey("content_markdown")
                            && call.getInput().containsKey("summary")) {
                        results.add(new StagePublication(id, stage, call.getInput(),
                                receipt.path("artifact_file_ref").asText(""),
                                receipt.path("artifact_sha256").asText("")));
                    }
                }
            }
        }
        return results;
    }

    /** 校验内部工具的结构化成功回执。旧快照缺字段或回执无法解析时不据此裁剪。 */
    static JsonNode acceptedReceipt(ToolResultBlock result, ObjectMapper mapper) {
        if (result.getState() == ToolResultState.SUCCESS && result.getOutput().size() == 1
                && result.getOutput().get(0) instanceof TextBlock text) {
            try {
                JsonNode value = mapper.readTree(text.getText());
                if (value != null && value.path("accepted").isBoolean() && value.path("accepted").asBoolean()) {
                    return value;
                }
            } catch (JsonProcessingException ignored) {
                // 旧版非 JSON 回执不能证明阶段推进或发布成功。
            }
        }
        return mapper.missingNode();
    }

    /** 为推理构造有界摘要。数据放不下时只保留短标量和文件引用，并明确提示按 ID 读取完整产物。 */
    Map<String, Object> handoff(ObjectMapper mapper, int dataBudget) throws JsonProcessingException {
        return handoff(mapper, dataBudget, null);
    }

    /** 文件引用与摘要不占用 data 预算，容器路径按本次运行生效的工作根重建。 */
    Map<String, Object> handoff(ObjectMapper mapper, int dataBudget, String sandboxWorkspaceRoot)
            throws JsonProcessingException {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stage_code", stage);
        item.put("stage_result_id", id);
        if (!artifactFileRef.isBlank()) {
            item.put("artifact_file_ref", artifactFileRef);
            item.put("artifact_sha256", artifactSha256);
            if (sandboxWorkspaceRoot != null) {
                Path root = Path.of(SandboxWorkspacePathResolver.normalizeWorkspaceRoot(sandboxWorkspaceRoot));
                item.put("artifact_container_path", root.resolve(artifactFileRef).normalize().toString());
            }
        }
        String summary = String.valueOf(input.getOrDefault("summary", ""));
        int end = summary.offsetByCodePoints(0, Math.min(512, summary.codePointCount(0, summary.length())));
        item.put("summary", summary.substring(0, end));
        if (end < summary.length()) {
            item.put("summary_truncated", true);
        }
        Object data = input.getOrDefault("data", Map.of());
        if (mapper.writeValueAsString(data).length() <= dataBudget) {
            item.put("data", data);
        } else {
            item.put("data_truncated", true);
            if (data instanceof Map<?, ?> fields) {
                Map<String, Object> preview = new LinkedHashMap<>();
                int remaining = dataBudget;
                // 优先传递短文件引用，再使用剩余预算携带其他标量。
                var entries = fields.entrySet().stream().sorted(java.util.Comparator.comparing(
                        entry -> !String.valueOf(entry.getKey()).endsWith("file_ref"))).toList();
                for (var field : entries) {
                    Object value = field.getValue();
                    if (value instanceof String || value instanceof Boolean || value instanceof Number) {
                        String key = String.valueOf(field.getKey());
                        int size = key.length() + mapper.writeValueAsString(value).length() + 4;
                        if (size <= remaining) {
                            preview.put(key, value);
                            remaining -= size;
                        }
                    }
                }
                item.put("data_preview", preview);
            }
        }
        return item;
    }
}
