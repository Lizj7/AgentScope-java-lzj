package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.harness.agent.middleware.HarnessRuntimeMiddleware;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * 基于 AgentScope 原生 {@link HarnessRuntimeMiddleware} 的结构化大工具结果自动落盘中间件。
 *
 * <p>在每次模型推理（{@code onReasoning}）前扫描对话历史中的工具返回消息：
 * 当原始返回超过字符数阈值或包含超过条数阈值的 JSON 数组时，自动将格式化后的完整结果写入
 * 当前任务隔离工作区 {@code tasks/<sessionId>/work/tool_results/}，并在模型上下文中替换为
 * 包含 {@code file_ref}、各数组总条数、字段 Schema 与前 N 条样例的精简摘要，引导模型通过
 * {@code task_read_json_page} / {@code read_file} 渐进式逐页读取与核查，避免长上下文“中间迷失”导致漏行。
 */
@Slf4j
public class StructuredToolResultOffloadMiddleware implements HarnessRuntimeMiddleware {

    /** 标记已卸载的 ToolResultBlock metadata key，防止重复卸载。 */
    static final String OFFLOADED_METADATA_KEY = "platform.tool_result_offloaded";

    /** 默认不参与卸载的工具集合（工作流控制工具、技能读取及工作区渐进读取/台账工具自身）。 */
    public static final Set<String> DEFAULT_EXCLUDED_TOOLS =
            Set.of(
                    "UpdateStage",
                    "PublishStageResult",
                    "ReadStageResult",
                    "ReadStageInput",
                    "RequestHumanInput",
                    "load_skill_through_path",
                    "read_file",
                    "grep_files",
                    "glob_files",
                    "list_files",
                    "task_list_work_files",
                    "task_read_json_page",
                    "task_filter_json",
                    "task_record_screening_decisions",
                    "task_verify_screening_ledger",
                    "ExecuteCustomerScreening",
                    "SavePatrolReport");

    private final Path taskWorkDir;
    private final ObjectMapper objectMapper;
    private final ObjectMapper prettyMapper;
    private final int maxResultChars;
    private final int maxArrayItems;
    private final int previewItems;
    private final int previewTextChars;
    private final Set<String> excludedTools;
    private final AtomicInteger sequence = new AtomicInteger(0);
    private final Map<String, String> fingerprintToPlaceholder = new ConcurrentHashMap<>();

    /** 使用默认的文本预览长度与排除列表。 */
    public StructuredToolResultOffloadMiddleware(
            Path taskWorkDir,
            ObjectMapper objectMapper,
            int maxResultChars,
            int maxArrayItems,
            int previewItems) {
        this(taskWorkDir, objectMapper, maxResultChars, maxArrayItems, previewItems, 1200, DEFAULT_EXCLUDED_TOOLS);
    }

    /** 受控工具的精简回执与原有平台工具一样直接保留。 */
    public StructuredToolResultOffloadMiddleware(Path taskWorkDir, ObjectMapper mapper, int maxChars,
            int maxItems, int previews, Set<String> controlledTools) {
        this(taskWorkDir, mapper, maxChars, maxItems, previews, 1200,
                java.util.stream.Stream.concat(DEFAULT_EXCLUDED_TOOLS.stream(), controlledTools.stream())
                        .collect(java.util.stream.Collectors.toUnmodifiableSet()));
    }

    /** 按任务目录和配置阈值初始化本次执行的卸载策略。 */
    public StructuredToolResultOffloadMiddleware(
            Path taskWorkDir,
            ObjectMapper objectMapper,
            int maxResultChars,
            int maxArrayItems,
            int previewItems,
            int previewTextChars,
            Set<String> excludedTools) {
        this.taskWorkDir = taskWorkDir.toAbsolutePath().normalize();
        this.objectMapper = objectMapper;
        this.prettyMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.maxResultChars = Math.max(1000, maxResultChars);
        this.maxArrayItems = Math.max(5, maxArrayItems);
        this.previewItems = Math.max(1, Math.min(previewItems, 10));
        this.previewTextChars = Math.max(200, previewTextChars);
        this.excludedTools = excludedTools == null ? DEFAULT_EXCLUDED_TOOLS : excludedTools;
    }

    /** 【响应式事件流拦截 | 返回 Flux】推理前将超大工具返回卸载到任务 NAS 目录并替换为结构化摘要。 */
    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent,
            RuntimeContext context,
            ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        List<Msg> originalMessages = input.messages();
        if (originalMessages == null || originalMessages.isEmpty()) {
            return next.apply(input);
        }

        boolean changed = false;
        List<Msg> updatedMessages = new ArrayList<>(originalMessages.size());
        for (Msg msg : originalMessages) {
            Msg processed = maybeOffloadMessage(msg);
            if (processed != msg) {
                changed = true;
            }
            updatedMessages.add(processed);
        }
        if (!changed) {
            return next.apply(input);
        }
        return next.apply(new ReasoningInput(updatedMessages, input.tools(), input.options()));
    }

    /** 只替换工具返回，保留消息身份和所有非工具消息。 */
    private Msg maybeOffloadMessage(Msg msg) {
        if (msg == null || msg.getRole() != MsgRole.TOOL) {
            return msg;
        }
        List<ContentBlock> blocks = msg.getContent();
        if (blocks == null || blocks.isEmpty()) {
            return msg;
        }
        boolean blockChanged = false;
        List<ContentBlock> newBlocks = new ArrayList<>(blocks.size());
        for (ContentBlock block : blocks) {
            if (block instanceof ToolResultBlock toolResult) {
                ToolResultBlock replaced = maybeOffloadToolResult(toolResult);
                if (replaced != toolResult) {
                    blockChanged = true;
                }
                newBlocks.add(replaced);
            } else {
                newBlocks.add(block);
            }
        }
        if (!blockChanged) {
            return msg;
        }
        return Msg.builder()
                .id(msg.getId())
                .name(msg.getName())
                .role(msg.getRole())
                .content(newBlocks)
                .metadata(msg.getMetadata())
                .timestamp(msg.getTimestamp())
                .build();
    }

    /** 检查单个返回的长度、数组大小和排除列表，复用已落盘的摘要。 */
    private ToolResultBlock maybeOffloadToolResult(ToolResultBlock block) {
        if (isAlreadyOffloaded(block)) {
            return block;
        }
        String toolName = block.getName() == null ? "tool" : block.getName();
        if (excludedTools.contains(toolName)) {
            return block;
        }
        String rawText = extractText(block);
        if (rawText == null || rawText.isBlank()) {
            return block;
        }

        JsonNode parsedJson = tryParseJson(rawText);
        List<Map<String, Object>> arrays =
                parsedJson == null ? List.of() : TaskWorkspaceDataService.inspectArrays(parsedJson);
        int largestArraySize =
                arrays.stream()
                        .mapToInt(a -> ((Number) a.getOrDefault("total_items", 0)).intValue())
                        .max()
                        .orElse(0);

        boolean shouldOffload =
                rawText.length() > maxResultChars || largestArraySize > maxArrayItems;
        if (!shouldOffload) {
            return block;
        }

        String fingerprint = buildFingerprint(block.getId(), toolName, rawText);
        String placeholder =
                fingerprintToPlaceholder.computeIfAbsent(
                        fingerprint,
                        ignored -> writeAndBuildPlaceholder(toolName, block.getId(), rawText, parsedJson, arrays));
        if (placeholder == null) {
            return block;
        }

        Map<String, Object> newMeta = new LinkedHashMap<>();
        if (block.getMetadata() != null) {
            newMeta.putAll(block.getMetadata());
        }
        newMeta.put(OFFLOADED_METADATA_KEY, true);

        return ToolResultBlock.builder()
                .id(block.getId())
                .name(block.getName())
                .output(TextBlock.builder().text(placeholder).build())
                .metadata(newMeta)
                .state(block.getState())
                .build();
    }

    /** 将大结果格式化落盘至 {@code work/tool_results/} 并构造精简结构化摘要；写盘失败返回 null 降级保留原文。 */
    private String writeAndBuildPlaceholder(
            String toolName,
            String callId,
            String rawText,
            JsonNode parsedJson,
            List<Map<String, Object>> arrays) {
        try {
            Path outDir = taskWorkDir.resolve(TaskWorkspaceDataService.TOOL_RESULTS_DIR).normalize();
            Files.createDirectories(outDir);
            int seq = sequence.incrementAndGet();
            String safeTool = sanitize(toolName);
            String safeCall = sanitize(callId == null || callId.isBlank() ? "call" : callId);
            if (safeCall.length() > 24) {
                safeCall = safeCall.substring(safeCall.length() - 24);
            }
            String ext = parsedJson != null ? ".json" : ".txt";
            String fileName = String.format("%03d_%s_%s%s", seq, safeTool, safeCall, ext);
            Path targetFile = outDir.resolve(fileName).normalize();
            if (!targetFile.startsWith(taskWorkDir)) {
                throw new IllegalStateException("卸载目标路径越界: " + targetFile);
            }

            // JSON 自动 pretty-print 落盘，确保即便模型使用原生 read_file(offset, limit) 也可按行分页
            String contentToWrite =
                    parsedJson != null ? prettyMapper.writeValueAsString(parsedJson) : rawText;
            Path tmp = targetFile.resolveSibling(fileName + ".tmp");
            Files.writeString(tmp, contentToWrite, StandardCharsets.UTF_8);
            Files.move(tmp, targetFile, StandardCopyOption.REPLACE_EXISTING);

            String fileRef = TaskWorkspaceDataService.TOOL_RESULTS_DIR + "/" + fileName;
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("offloaded", true);
            summary.put("tool_name", toolName);
            summary.put("file_ref", fileRef);
            summary.put("total_chars", rawText.length());

            if (parsedJson != null) {
                summary.put("arrays", arrays);
                addPrimaryArrayPreview(summary, parsedJson, arrays);
                summary.put(
                        "next_action_hint",
                        "完整结果已落盘至 "
                                + fileRef
                                + "。严禁仅凭样例下结论！请使用 task_read_json_page(file_ref=\""
                                + fileRef
                                + "\", offset=0, limit=25) 逐页遍历全部记录（或使用 task_filter_json / read_file），"
                                + "并用 task_record_screening_decisions + task_verify_screening_ledger 核对 100% 覆盖率。");
            } else {
                String preview = rawText.substring(0, Math.min(previewTextChars, rawText.length()));
                summary.put("preview_text", preview);
                summary.put(
                        "next_action_hint",
                        "完整文本已落盘至 " + fileRef + "，请使用 read_file(path=\"" + fileRef + "\", offset=0, limit=200) 分段读取。");
            }

            log.info(
                    "[TOOL-OFFLOAD] 大工具结果已卸载落盘 tool={} chars={} arrays={} file={}",
                    toolName, rawText.length(), arrays.size(), fileRef);
            return objectMapper.writeValueAsString(summary);
        } catch (IOException e) {
            log.warn("[TOOL-OFFLOAD] 工具结果落盘失败，降级保留原文 tool={} err={}", toolName, e.getMessage());
            return null;
        }
    }

    /** 选择最大数组并记录分页所需路径、总数及有限样本。 */
    private void addPrimaryArrayPreview(
            Map<String, Object> summary, JsonNode root, List<Map<String, Object>> arrays) {
        if (arrays.isEmpty()) {
            return;
        }
        Map<String, Object> primary = arrays.get(0);
        int maxCount = -1;
        for (Map<String, Object> arr : arrays) {
            int count = ((Number) arr.getOrDefault("total_items", 0)).intValue();
            if (count > maxCount) {
                maxCount = count;
                primary = arr;
            }
        }
        String primaryPath = String.valueOf(primary.get("path"));
        JsonNode arrayNode = locateByPath(root, primaryPath);
        if (arrayNode != null && arrayNode.isArray()) {
            List<Object> samples = new ArrayList<>();
            int limit = Math.min(previewItems, arrayNode.size());
            for (int i = 0; i < limit; i++) {
                samples.add(objectMapper.convertValue(arrayNode.get(i), Object.class));
            }
            summary.put("primary_array_path", primaryPath);
            summary.put("primary_total_items", arrayNode.size());
            summary.put("sample_items", samples);
        }
    }

    /** 按点分路径查找摘要所引用的数组。 */
    private static JsonNode locateByPath(JsonNode root, String path) {
        if ("$".equals(path) || path == null || path.isBlank()) {
            return root;
        }
        JsonNode cursor = root;
        for (String seg : path.split("\\.")) {
            if (cursor == null || !cursor.isObject()) {
                return null;
            }
            cursor = cursor.get(seg);
        }
        return cursor;
    }

    /** 检查结果是否已经替换为落盘引用。 */
    private boolean isAlreadyOffloaded(ToolResultBlock block) {
        Map<String, Object> meta = block.getMetadata();
        return meta != null && Boolean.TRUE.equals(meta.get(OFFLOADED_METADATA_KEY));
    }

    /** 按原始顺序合并文本块，保留块间换行。 */
    private static String extractText(ToolResultBlock block) {
        List<ContentBlock> outputs = block.getOutput();
        if (outputs == null || outputs.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ContentBlock content : outputs) {
            if (content instanceof TextBlock tb && tb.getText() != null) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(tb.getText());
            }
        }
        return sb.toString();
    }

    /** 尝试解析结构化对象或数组，普通文本走预览逻辑。 */
    private JsonNode tryParseJson(String text) {
        String trimmed = text.trim();
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) {
            return null;
        }
        try {
            return objectMapper.readTree(trimmed);
        } catch (Exception e) {
            return null;
        }
    }

    /** 按调用标识、工具名及输出内容识别重复卸载。 */
    private static String buildFingerprint(String callId, String toolName, String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            return (callId == null ? "" : callId) + ":" + toolName + ":" + HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return (callId == null ? "" : callId) + ":" + toolName + ":" + text.length();
        }
    }

    /** 将工具名规范化为可用于工作区文件名的片段。 */
    private static String sanitize(String raw) {
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_\\-]", "_").replaceAll("_+", "_");
        return cleaned.isBlank() ? "item" : cleaned;
    }
}
