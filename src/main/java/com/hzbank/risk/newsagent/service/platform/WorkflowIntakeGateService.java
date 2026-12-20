package com.hzbank.risk.newsagent.service.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.WorkflowIntakeGateProperties;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository.AgentOrchestratorProfile;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.util.LlmSessionContext;
import com.hzbank.risk.newsagent.util.LogSupport;
import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 受控工作流智能体入口前置轻量准入门禁服务（零领域硬编码、严格 fail-open）。
 *
 * <p>仅对显式 {@code @agentId} 且绑定了受控 workflow 清单的智能体生效，采用两层判定：
 * <ol>
 *   <li>第一层（零耗时确定性快筛）：无附件时直接拦截纯空白、纯标点与常见纯寒暄/测试短语；</li>
 *   <li>第二层（轻量通用 LLM 准入判定）：仅针对无附件且长度不超过阈值的短文本，动态读取目标智能体
 *       名称、说明与总控 SKILL 简介判定是否包含具体任务对象；超时、调用异常或输出不可解析时严格
 *       fail-open 放行，避免误拦正常业务请求。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowIntakeGateService {

    /** 剥离 YAML frontmatter 以便提取总控 SKILL 简介。 */
    private static final Pattern FRONTMATTER_PATTERN =
            Pattern.compile("^---\\s*\\R.*?\\R---\\s*(?:\\R|$)", Pattern.DOTALL);

    /** 首尾空白、标点及符号字符（用于快筛归一化）。 */
    private static final Pattern EDGE_NOISE_PATTERN =
            Pattern.compile("^[\\s\\p{P}\\p{S}]+|[\\s\\p{P}\\p{S}]+$");

    /** 连续空白压缩为单个空格。 */
    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile("\\s+");

    /** 总控 SKILL 正文简介截断上限，保持提示词极轻。 */
    private static final int MAX_ORCHESTRATOR_BRIEF_CHARS = 240;

    /** 轻量 LLM 准入判定线程池固定工作线程数。 */
    private static final int GATE_EXECUTOR_THREADS = 4;

    /** 轻量 LLM 准入判定线程池有界队列容量，满载时直接拒绝并按 fail-open 放行。 */
    private static final int GATE_QUEUE_CAPACITY = 64;

    /** 零耗时确定性快筛的常见纯寒暄、礼貌回应与无意义测试短语集合（小写归一化）。 */
    private static final Set<String> DETERMINISTIC_REJECT_PHRASES =
            Set.of(
                    "你好",
                    "您好",
                    "你好啊",
                    "你好呀",
                    "您好啊",
                    "哈喽",
                    "哈罗",
                    "嗨",
                    "hi",
                    "hello",
                    "hey",
                    "hola",
                    "早上好",
                    "早安",
                    "上午好",
                    "中午好",
                    "下午好",
                    "晚上好",
                    "晚安",
                    "在吗",
                    "在么",
                    "在不在",
                    "有人吗",
                    "有人在吗",
                    "忙吗",
                    "谢谢",
                    "谢谢你",
                    "谢谢您",
                    "非常感谢",
                    "多谢",
                    "感谢",
                    "thanks",
                    "thank you",
                    "thx",
                    "ok",
                    "okay",
                    "好的",
                    "好",
                    "收到",
                    "明白",
                    "知道了",
                    "嗯",
                    "嗯嗯",
                    "哦",
                    "哦哦",
                    "再见",
                    "拜拜",
                    "bye",
                    "goodbye",
                    "测试",
                    "测试一下",
                    "测试下",
                    "test",
                    "testing",
                    "ping",
                    "0",
                    "1",
                    "11",
                    "111",
                    "123",
                    "1234",
                    "123456",
                    "a",
                    "aa",
                    "aaa");

    private final WorkflowIntakeGateProperties properties;
    private final PlatformProperties platformProperties;
    private final RuntimeConfigurationRepository configurationRepository;
    private final WorkflowManifestValidator workflowValidator;
    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;

    /** 轻量 LLM 准入判定独立守护线程池，确保短超时中断不阻塞调用线程。 */
    private final ExecutorService gateExecutor = createGateExecutor();

    /**
     * 对显式指定的智能体请求执行入口前置准入判定。
     *
     * @param agentId        显式指定的目标智能体 ID
     * @param userContent    当前用户输入文本
     * @param hasAttachments 是否附带图片/文件附件
     * @param conversationId 所属对话 ID（用于透传 LLM 会话上下文）
     * @return 准入判定结果
     */
    public IntakeDecision evaluate(
            String agentId, String userContent, boolean hasAttachments, String conversationId) {
        long start = System.nanoTime();
        if (!properties.isEnabled() || agentId == null || agentId.isBlank()) {
            return new IntakeDecision(
                    false, true, agentId, "门禁未启用或未指定智能体", LogSupport.costMs(start));
        }

        Optional<AgentOrchestratorProfile> profileOpt =
                configurationRepository.findOrchestratorProfile(agentId);
        if (profileOpt.isEmpty()) {
            return new IntakeDecision(
                    false, true, agentId, "目标智能体非受控总控模式", LogSupport.costMs(start));
        }
        AgentOrchestratorProfile profile = profileOpt.get();
        String targetName = resolveTargetName(profile);
        if (!workflowValidator.hasWorkflowManifest(profile.orchestratorMarkdown())) {
            return new IntakeDecision(
                    false, true, targetName, "自由模式智能体直接放行", LogSupport.costMs(start));
        }

        if (hasAttachments) {
            return new IntakeDecision(
                    true, true, targetName, "包含附件直接放行", LogSupport.costMs(start));
        }

        String fastRejectReason = matchDeterministicReject(userContent);
        if (fastRejectReason != null) {
            long costMs = LogSupport.costMs(start);
            log.info(
                    "[前置准入门禁] 命中确定性快筛拦截 targetAgent={} reason={} costMs={}",
                    LogSupport.summary(targetName),
                    LogSupport.summary(fastRejectReason),
                    costMs);
            return new IntakeDecision(true, false, targetName, fastRejectReason, costMs);
        }

        String trimmed = userContent.strip();
        int maxChars = properties.getMaxLlmCheckChars();
        if (maxChars > 0 && trimmed.length() > maxChars) {
            return new IntakeDecision(
                    true, true, targetName, "长文本输入直接放行", LogSupport.costMs(start));
        }

        return evaluateWithLightweightLlm(profile, targetName, trimmed, conversationId, start);
    }

    /** 构造未启用主智能体兜底时的通用礼貌引导文案（零领域硬编码）。 */
    public String buildGuidanceMessage(String targetAgentName) {
        String displayName =
                (targetAgentName == null || targetAgentName.isBlank())
                        ? "当前专职智能体"
                        : targetAgentName;
        return "您好！【"
                + displayName
                + "】是专职工作流智能体，需要您提供具体的任务对象、事件或问题线索才能启动处理；"
                + "请直接补充具体任务内容，如需日常寒暄或常规咨询，可取消 @ 选定后再提问。";
    }

    /** 容器关闭时释放门禁判定守护线程池。 */
    @PreDestroy
    public void shutdown() {
        gateExecutor.shutdownNow();
    }

    /** 第一层零耗时确定性快筛：命中空输入、纯标点或常见纯寒暄/测试短语时返回拦截原因，否则返回 null。 */
    private String matchDeterministicReject(String content) {
        if (content == null || content.isBlank()) {
            return "输入为空白内容";
        }
        String stripped = EDGE_NOISE_PATTERN.matcher(content).replaceAll("");
        if (stripped.isEmpty()) {
            return "输入仅包含空白或标点符号";
        }
        String normalized =
                MULTI_SPACE_PATTERN.matcher(stripped).replaceAll(" ").toLowerCase(Locale.ROOT);
        if (DETERMINISTIC_REJECT_PHRASES.contains(normalized)) {
            return "命中纯寒暄或测试短语";
        }
        return null;
    }

    /** 第二层轻量通用 LLM 准入判定：带短超时并严格 fail-open。 */
    private IntakeDecision evaluateWithLightweightLlm(
            AgentOrchestratorProfile profile,
            String targetName,
            String userContent,
            String conversationId,
            long startNanos) {
        String modelName = platformProperties.getLlmModel();
        String prompt = buildGatePrompt(profile, targetName, userContent);
        Map<String, String> mdcSnapshot = MdcUtils.getCopyOfContextMap();
        long timeoutMs = Math.max(100L, properties.getLlmTimeoutMs());

        Future<String> future = null;
        String rawResponse;
        try {
            future =
                    gateExecutor.submit(
                            () -> {
                                try (MdcScope ignored = MdcScope.withSnapshot(mdcSnapshot)) {
                                    if (conversationId != null && !conversationId.isBlank()) {
                                        LlmSessionContext.set(conversationId);
                                    }
                                    try {
                                        Msg msg =
                                                Msg.builder()
                                                        .role(MsgRole.USER)
                                                        .textContent(prompt)
                                                        .build();
                                        return chatModel.generate(modelName, List.of(msg));
                                    } finally {
                                        LlmSessionContext.clear();
                                    }
                                }
                            });
            rawResponse = future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException rejectedException) {
            long costMs = LogSupport.costMs(startNanos);
            log.warn(
                    "[前置准入门禁] 门禁线程池队列已满，按 fail-open 放行 targetAgent={} costMs={}",
                    LogSupport.summary(targetName),
                    costMs);
            return new IntakeDecision(true, true, targetName, "门禁队列已满，默认放行", costMs);
        } catch (TimeoutException timeoutException) {
            future.cancel(true);
            long costMs = LogSupport.costMs(startNanos);
            log.warn(
                    "[前置准入门禁] 轻量模型判定超时，按 fail-open 放行 targetAgent={} timeoutMs={} costMs={}",
                    LogSupport.summary(targetName),
                    timeoutMs,
                    costMs);
            return new IntakeDecision(true, true, targetName, "轻量判定超时，默认放行", costMs);
        } catch (InterruptedException interruptedException) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            long costMs = LogSupport.costMs(startNanos);
            log.warn(
                    "[前置准入门禁] 轻量模型判定被中断，按 fail-open 放行 targetAgent={} costMs={}",
                    LogSupport.summary(targetName),
                    costMs);
            return new IntakeDecision(true, true, targetName, "轻量判定中断，默认放行", costMs);
        } catch (ExecutionException executionException) {
            Throwable cause =
                    executionException.getCause() == null
                            ? executionException
                            : executionException.getCause();
            long costMs = LogSupport.costMs(startNanos);
            log.warn(
                    "[前置准入门禁] 轻量模型判定异常，按 fail-open 放行 targetAgent={} error={} costMs={}",
                    LogSupport.summary(targetName),
                    LogSupport.error(cause),
                    costMs);
            return new IntakeDecision(true, true, targetName, "轻量判定异常，默认放行", costMs);
        } catch (RuntimeException runtimeException) {
            long costMs = LogSupport.costMs(startNanos);
            log.warn(
                    "[前置准入门禁] 轻量模型调度异常，按 fail-open 放行 targetAgent={} error={} costMs={}",
                    LogSupport.summary(targetName),
                    LogSupport.error(runtimeException),
                    costMs);
            return new IntakeDecision(true, true, targetName, "轻量判定异常，默认放行", costMs);
        }

        return parseLlmDecision(rawResponse, targetName, startNanos);
    }

    /** 严格解析 LLM 输出的 JSON 判定结果；格式不合法或缺少布尔 accepted 字段时严格 fail-open。 */
    private IntakeDecision parseLlmDecision(
            String rawResponse, String targetName, long startNanos) {
        long costMs = LogSupport.costMs(startNanos);
        if (rawResponse == null || rawResponse.isBlank()) {
            log.warn(
                    "[前置准入门禁] 轻量模型返回空响应，按 fail-open 放行 targetAgent={} costMs={}",
                    LogSupport.summary(targetName),
                    costMs);
            return new IntakeDecision(true, true, targetName, "模型返回空响应，默认放行", costMs);
        }
        try {
            JsonNode node = parseJsonObject(rawResponse);
            if (node == null
                    || !node.isObject()
                    || !node.has("accepted")
                    || !node.get("accepted").isBoolean()) {
                log.warn(
                        "[前置准入门禁] 轻量模型返回缺少布尔 accepted 字段，按 fail-open 放行 targetAgent={} costMs={}",
                        LogSupport.summary(targetName),
                        costMs);
                return new IntakeDecision(
                        true, true, targetName, "判定结果字段缺失，默认放行", costMs);
            }
            boolean accepted = node.get("accepted").asBoolean();
            String reason =
                    node.hasNonNull("reason") ? node.get("reason").asText("").strip() : "";
            if (reason.isEmpty()) {
                reason = accepted ? "包含具体任务对象" : "未包含可启动专职流程的具体任务对象";
            }
            if (accepted) {
                log.info(
                        "[前置准入门禁] 轻量模型判定放行 targetAgent={} reason={} costMs={}",
                        LogSupport.summary(targetName),
                        LogSupport.summary(reason),
                        costMs);
            } else {
                log.info(
                        "[前置准入门禁] 轻量模型判定拦截 targetAgent={} reason={} costMs={}",
                        LogSupport.summary(targetName),
                        LogSupport.summary(reason),
                        costMs);
            }
            return new IntakeDecision(true, accepted, targetName, reason, costMs);
        } catch (Exception exception) {
            log.warn(
                    "[前置准入门禁] 轻量模型返回非合法 JSON，按 fail-open 放行 targetAgent={} error={} costMs={}",
                    LogSupport.summary(targetName),
                    LogSupport.error(exception),
                    costMs);
            return new IntakeDecision(true, true, targetName, "判定 JSON 解析失败，默认放行", costMs);
        }
    }

    /** 清理可选代码块包裹并解析 JSON 对象节点。 */
    private JsonNode parseJsonObject(String rawResponse) throws Exception {
        String cleaned = rawResponse.strip();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            if (firstNewline >= 0) {
                cleaned = cleaned.substring(firstNewline + 1);
            }
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
            cleaned = cleaned.strip();
        }
        try {
            return objectMapper.readTree(cleaned);
        } catch (Exception firstFailure) {
            int startIdx = cleaned.indexOf('{');
            int endIdx = cleaned.lastIndexOf('}');
            if (startIdx >= 0 && endIdx > startIdx) {
                return objectMapper.readTree(cleaned.substring(startIdx, endIdx + 1));
            }
            throw firstFailure;
        }
    }

    /** 动态构造零领域硬编码的轻量准入判定提示词。 */
    private String buildGatePrompt(
            AgentOrchestratorProfile profile, String targetName, String userContent) {
        String agentDesc =
                (profile.agentDescription() == null || profile.agentDescription().isBlank())
                        ? "专职工作流智能体"
                        : profile.agentDescription().strip();
        String orchestratorBrief = extractOrchestratorBrief(profile);
        StringBuilder sb = new StringBuilder(512);
        sb.append("你是专职工作流智能体的入口准入判定器。")
                .append("请判断“当前用户输入”是否包含足以启动目标专职工作流的具体任务对象、事件、主题或指令。\n\n");
        sb.append("目标智能体信息：\n");
        sb.append("- 名称：").append(targetName).append('\n');
        sb.append("- 说明：").append(agentDesc).append('\n');
        if (!orchestratorBrief.isEmpty()) {
            sb.append("- 总控流程简介：").append(orchestratorBrief).append('\n');
        }
        sb.append("\n判定原则（宁宽勿严，避免误拦正常业务请求）：\n");
        sb.append(
                "1. 返回 accepted=false：仅当用户输入明显属于纯寒暄问候、感谢致谢、测试字符、无具体对象的闲聊、")
                .append("泛泛询问智能体能力、或未给出任何具体处理对象/事件线索的模糊请求。\n");
        sb.append(
                "2. 返回 accepted=true：只要用户输入包含具体实体、事件、主题、问题、代码或明确任务线索")
                .append("（哪怕只有几个字），即应放行。\n\n");
        sb.append("当前用户输入：\n\"\"\"\n");
        sb.append(userContent);
        sb.append("\n\"\"\"\n\n");
        sb.append("请严格仅输出一行 JSON，不要包含 Markdown 代码块或任何额外说明：\n");
        sb.append("{\"accepted\": true或false, \"reason\": \"不超过20字的简短中文原因\"}");
        return sb.toString();
    }

    /** 动态提取总控 SKILL 简介（优先取 description，不足时补充去 frontmatter 后的正文前段）。 */
    private String extractOrchestratorBrief(AgentOrchestratorProfile profile) {
        StringBuilder sb = new StringBuilder();
        if (profile.orchestratorSkillName() != null && !profile.orchestratorSkillName().isBlank()) {
            sb.append(profile.orchestratorSkillName().strip());
        }
        if (profile.orchestratorSkillDescription() != null
                && !profile.orchestratorSkillDescription().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append("：");
            }
            sb.append(profile.orchestratorSkillDescription().strip());
        }
        if (sb.length() < 40
                && profile.orchestratorMarkdown() != null
                && !profile.orchestratorMarkdown().isBlank()) {
            String body = stripFrontmatter(profile.orchestratorMarkdown());
            String compact = MULTI_SPACE_PATTERN.matcher(body).replaceAll(" ").strip();
            if (!compact.isEmpty()) {
                if (!sb.isEmpty()) {
                    sb.append("；");
                }
                sb.append(
                        compact.length() <= MAX_ORCHESTRATOR_BRIEF_CHARS
                                ? compact
                                : compact.substring(0, MAX_ORCHESTRATOR_BRIEF_CHARS));
            }
        }
        return sb.toString();
    }

    /** 剥离 Markdown 顶部 YAML frontmatter。 */
    private String stripFrontmatter(String markdown) {
        Matcher matcher = FRONTMATTER_PATTERN.matcher(markdown.strip());
        return matcher.find() ? markdown.strip().substring(matcher.end()) : markdown.strip();
    }

    /** 提取智能体展示名称，名称为空时回退至 agentId。 */
    private String resolveTargetName(AgentOrchestratorProfile profile) {
        return (profile.agentName() != null && !profile.agentName().isBlank())
                ? profile.agentName().strip()
                : profile.agentId();
    }

    /** 创建有界守护线程池，供轻量 LLM 准入判定执行可中断的短超时调用；队列满载时直接拒绝由调用方 fail-open。 */
    private static ExecutorService createGateExecutor() {
        AtomicInteger counter = new AtomicInteger(1);
        return new ThreadPoolExecutor(
                GATE_EXECUTOR_THREADS,
                GATE_EXECUTOR_THREADS,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(GATE_QUEUE_CAPACITY),
                runnable -> {
                    Thread thread =
                            new Thread(runnable, "workflow-intake-gate-" + counter.getAndIncrement());
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy());
    }

    /**
     * 入口前置准入判定结果。
     *
     * @param controlledWorkflow 目标智能体是否绑定受控 workflow 清单
     * @param accepted           是否允许进入目标智能体任务创建
     * @param targetAgentName    目标智能体名称（供日志与引导文案使用）
     * @param reason             简洁中文判定原因
     * @param costMs             判定耗时（毫秒）
     */
    public record IntakeDecision(
            boolean controlledWorkflow,
            boolean accepted,
            String targetAgentName,
            String reason,
            long costMs) {}
}
