package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.McpClientFactory.ConnectedMcps;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PendingInteraction;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PendingAsyncJob;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.taskworkspace.StructuredToolResultOffloadMiddleware;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskFilterJsonTool;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskListWorkFilesTool;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskReadJsonPageTool;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskRecordScreeningDecisionsTool;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskVerifyScreeningLedgerTool;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskWorkspaceDataService;
import com.hzbank.risk.newsagent.runtime.taskworkspace.TaskWorkspaceToolSupport;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxFilesystemSpec;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxSandbox;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxState;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.ExceedMaxItersEvent;
import io.agentscope.core.event.ModelCallEndEvent;
import io.agentscope.core.event.RequireExternalExecutionEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ThinkingBlockDeltaEvent;
import io.agentscope.core.event.ToolCallDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultDataDeltaEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.GenerateReason;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.permission.PermissionBehavior;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionRule;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.state.InMemoryAgentStateStore;
import io.agentscope.core.tool.ToolResultMessageBuilder;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.exception.OpenAIException;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.IsolationScope;
import io.agentscope.harness.agent.filesystem.spec.LocalFilesystemSpec;
import io.agentscope.harness.agent.workspace.LocalFsMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;
import reactor.util.retry.Retry;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** AgentScope 智能体执行运行时，负责装配模型、SKILL、MCP 工具与沙箱并驱动事件流执行。 */
@Component
@lombok.RequiredArgsConstructor
public class AgentScopeRuntime {

    private static final Logger LOGGER = LoggerFactory.getLogger(AgentScopeRuntime.class);

    private static final int MAX_GUARD_CONTINUATIONS = 2;

    /** SSE 流瞬时断连最大重试次数。 */
    private static final int STREAM_MAX_RETRIES = 5;

    /** 首次重试等待秒数。 */
    private static final long STREAM_RETRY_INITIAL_DELAY_SECONDS = 3L;

    /** 重试退避上限秒数。 */
    private static final long STREAM_RETRY_MAX_DELAY_SECONDS = 15L;

    /** 检测存储卷路径中尚未被替换的动态占位符（如 {conversationId} / {taskSubPath}）。 */
    private static final Pattern UNRESOLVED_PLACEHOLDER_PATTERN =
            Pattern.compile("\\{[A-Za-z0-9_.-]+\\}");

    /** 沙箱开启时需要保留的内置文件/命令执行工具名集合（仅对子智能体生效，主智能体绝不开放沙箱）。 */
    private static final java.util.Set<String> SANDBOX_BUILTIN_TOOLS =
            java.util.Set.of(
                    "execute",
                    "read_file",
                    "write_file",
                    "edit_file",
                    "grep_files",
                    "glob_files",
                    "list_files");

    private final PlatformProperties properties;

    private final SandboxProperties sandboxProperties;

    private final RuntimeConfigurationRepository configurationRepository;

    private final SkillPackageMaterializer skillMaterializer;

    private final SessionPinnedSkillRepository skillRepository;

    private final McpClientFactory mcpClientFactory;

    private final RuntimeStateCodec stateCodec;

    private final RuntimeJournalService journalService;

    private final HumanInteractionContractService humanInteractionContracts;

    private final ObjectMapper objectMapper;

    private final AsyncServiceJobRegistry registry;

    /**
     * 会话执行协调器：registeringExecute 开始时读取 sessionId → conversationId 映射，注入 MCP
     * 请求头。coordinator 构造依赖本类，故此处用 @Lazy 字段注入打破初始化顺序约束（运行期才访问）。
     */
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private SessionExecutionCoordinator executionCoordinator;

    /** SDK 关闭适配器时会清空句柄。按会话保留到本轮结束，避免并发任务互相续期或销毁。 */
    private final Map<String, ActiveSandbox> activeSandboxes = new java.util.concurrent.ConcurrentHashMap<>();

    /** 控制权仅限平台自己创建的容器。 */
    private record ActiveSandbox(OpenSandboxSandbox sandbox, com.alibaba.opensandbox.sandbox.Sandbox handle) {}

    /** 【沙箱就绪回调】保存当前轮句柄，调试运行不占会话注册表。 */
    void trackSandbox(String sessionId, OpenSandboxSandbox sandbox) {
        if (sessionId != null && !sessionId.isBlank() && !sessionId.startsWith("debug-")) {
            activeSandboxes.put(sessionId, new ActiveSandbox(sandbox, sandbox.getHandle()));
        }
    }

    /** SDK 完成快照且工具和 MCP 已关闭后释放异步等待中的容器。NAS 任务目录保持不变。 */
    void releaseSandbox(String sessionId, boolean asyncPause) {
        ActiveSandbox active = activeSandboxes.remove(sessionId);
        if (!asyncPause || active == null || !active.sandbox().getSandboxState().isSandboxOwned()) {
            return;
        }
        try (var handle = active.handle()) {
            long startNanos = System.nanoTime();
            if (handle != null) {
                handle.kill();
            }
            LOGGER.info("[沙箱] 已销毁沙箱 sandboxId={} reason=异步作业挂起释放 costMs={}",
                    active.sandbox().getSandboxState().getSandboxId(), LogSupport.costMs(startNanos));
        } catch (Exception failure) {
            LOGGER.warn("[沙箱] 异步挂起释放沙箱失败，依赖 TTL 自动回收 sandboxId={} error={}",
                    active.sandbox().getSandboxState().getSandboxId(), LogSupport.error(failure));
        }
    }

    /**
     * 续期当前会话的沙箱 TTL（如果即将到期）。
     * 由 {@link SessionExecutionCoordinator} 的心跳定时任务调用。
     *
     * <p>续期策略（可配置）：
     * <ul>
     *   <li>到期前 {@code platform.sandbox.renewal-before} 触发续期</li>
     *   <li>每次续期延长 {@code platform.sandbox.renewal-extension}</li>
     *   <li>连续失败 {@code platform.sandbox.renewal-max-failures} 次后不再重试</li>
     * </ul>
     */
    void renewSandboxIfDue(String sessionId) {
        var active = activeSandboxes.get(sessionId);
        if (active == null) {
            return;
        }
        OpenSandboxSandbox sandbox = active.sandbox();
        if (!sandboxProperties.getRenewal().isEnabled()) {
            return;
        }
        try {
            int renewBeforeMinutes = (int) sandboxProperties.getRenewal().getBefore().toMinutes();
            boolean renewed =
                    sandbox.renewIfDue(renewBeforeMinutes, sandboxProperties.getRenewal().getExtension());
            if (renewed) {
                LOGGER.info(
                        "[沙箱续期] 心跳触发沙箱续期完成 sandboxId={}",
                        sandbox.getSandboxState().getSandboxId());
            }
        } catch (Exception e) {
            OpenSandboxState state = sandbox.getSandboxState();
            state.setRenewalFailures(state.getRenewalFailures() + 1);
            int maxFailures = sandboxProperties.getRenewal().getMaxFailures();
            LOGGER.warn(
                    "[沙箱续期] 沙箱续期失败 sandboxId={} failures={}/{}",
                    state.getSandboxId(),
                    state.getRenewalFailures(),
                    maxFailures,
                    e);
            if (state.getRenewalFailures() >= maxFailures) {
                LOGGER.error(
                        "[沙箱续期] 沙箱连续续期失败 {} 次，放弃续期并依赖剩余 TTL sandboxId={}",
                        maxFailures,
                        state.getSandboxId());
            }
        }
    }

    /**
     * 执行一次 agent run，是整个智能体执行流程的核心入口。
     *
     * <p>【异步执行体 | 由 SessionExecutionCoordinator 经 agentRuntimeExecutor 线程池调度】
     * 调用时机：在 {@link SessionExecutionCoordinator#submitCheckpointAsync} 中被异步线程池调度，
     * 在事务提交后的独立线程中运行。完整的执行链路为：
     * <pre>
     * SessionExecutionCoordinator.submitCheckpointAsync(checkpoint)
     *   └─ executor.execute(() → runCheckpointExecution(checkpoint))
     *        └─ this.registeringExecute(checkpoint, onAgentReady)
     *             ├─ ① 反序列化 Agent 定义与工作流
     *             ├─ ② 构建 AgentScope RuntimeContext
     *             ├─ ③ 连接 MCP 工具服务器
     *             ├─ ④ 构建 HarnessAgent
     *             ├─ ⑤ 回调 onAgentReady → 注册到协调器槽位（使 stop 可调用 agent.interrupt）
     *             ├─ ⑥ 执行主轮次 agent.stream(initialMessages)
     *             ├─ ⑦ 若主轮次结束但工作流未达终态 → 最多重试 2 次 continuation
     *             └─ ⑧ 根据最终状态返回 RuntimeResult (SUCCEEDED/FAILED/STOPPED/WAITING_HUMAN)
     * </pre>
     *
     * <p>用户中断由 SDK 的 {@code InterruptControl} 机制驱动（见 {@link HarnessAgent#interrupt}），
     * 在 reasoning/acting 迭代边界与每个模型流 chunk 处检查。触发后 SDK 走 {@code handleInterrupt}
     * 恢复流程并以 {@code GenerateReason.INTERRUPTED} 标记最终消息返回，流正常结束而非抛异常，
     * 本方法通过识别该标记按"已停止"处理（{@link RecordStatus#STOPPED}），
     * 不覆盖 {@code journalService.stopSession} 已在 DB 中标记的终态。
     *
     * <p>HarnessAgent 构建完成后立即通过 {@code onAgentReady} 回调注册到协调器，
     * 供后续 {@code SessionExecutionCoordinator.stop()} 调用 {@code agent.interrupt()} 触发 SDK 中断。
     *
     * @param checkpoint  运行时检查点，包含 sessionId/agentId/inputText/workflowSpec/workflowState 等
     * @param onAgentReady agent 就绪回调，参数为已构建完成、生命周期由本方法 try-with-resources 管理的 agent
     * @return 执行结果，包含终态、输出文本、序列化后的 agent state、工作流状态、待人工交互项等
     */
    public RuntimeResult registeringExecute(
            RuntimeCheckpoint checkpoint, Consumer<HarnessAgent> onAgentReady) {
        // === 0. 设置 LLM 请求头会话上下文（x-session-id = taskSessionId） ===
        com.hzbank.risk.newsagent.util.LlmSessionContext.set(checkpoint.sessionId());
        RuntimeResult result = null;
        try {
            result = doRegisteringExecute(checkpoint, onAgentReady);
            return result;
        } finally {
            com.hzbank.risk.newsagent.util.LlmSessionContext.clear();
            releaseSandbox(checkpoint.sessionId(), result != null && result.pendingAsyncJob() != null);
        }
    }

    /** 在已绑定 LLM 会话上下文的前提下执行单个智能体检查点。 */
    private RuntimeResult doRegisteringExecute(
            RuntimeCheckpoint checkpoint, Consumer<HarnessAgent> onAgentReady) {
        // === 1. 前置校验 ===
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED);
        }

        // === 2. 加载 Agent 定义与技能物料 ===
        AgentDefinition definition =
                configurationRepository.findPinnedAgent(
                        checkpoint.agentId(), checkpoint.bindingSnapshot());
        // 预先将技能文件落盘，供 AgentScope SDK 按路径读取；operNo 透传自 checkpoint（jng_agent_session.oper_no），
        // 拼在 conversation 段之前实现操作员级隔离
        long materializeStart = System.nanoTime();
        skillMaterializer.materializeRun(
                checkpoint.conversationId(), checkpoint.sessionId(), checkpoint.operNo(), definition.skills());
        LOGGER.info("[智能体运行时] SKILL 物料落盘完成 skillCount={} costMs={}",
                definition.skills() == null ? 0 : definition.skills().size(), LogSupport.costMs(materializeStart));
        WorkflowManifestValidator.WorkflowSpec workflowSpec =
                deserializeNullableJson(checkpoint.workflowSpec(), WorkflowManifestValidator.WorkflowSpec.class);
        boolean readOnlyResume = readOnlyResume(checkpoint, workflowSpec);
        boolean sandboxActive = sandboxProperties.isEnabled() && !readOnlyResume;
        Path taskRootDir =
                (properties.isToolOffloadEnabled() || sandboxActive || readOnlyResume)
                        ? skillMaterializer.resolveTaskRootDir(
                                checkpoint.conversationId(), checkpoint.sessionId(), checkpoint.operNo())
                        : null;
        String wsRoot = sandboxActive ? workspaceRoot() : null;
        if (wsRoot != null && sandboxProperties.isStrictAssetCheck()) {
            long preflightStart = System.nanoTime();
            try {
                SkillAssetIntegrityValidator.validateOrThrow(
                        definition.skills(), taskRootDir.resolve("skills"), wsRoot);
                LOGGER.info("[智能体运行时] SKILL 资产预检通过 skillCount={} costMs={}",
                        definition.skills() == null ? 0 : definition.skills().size(),
                        LogSupport.costMs(preflightStart));
            } catch (IllegalStateException failure) {
                LOGGER.error("[智能体运行时] SKILL 资产预检失败 costMs={} error={}",
                        LogSupport.costMs(preflightStart), LogSupport.error(failure));
                auditAssetFailure(checkpoint, failure);
                throw failure;
            }
        }
        String taskRelativeSubPath =
                sandboxActive
                        ? skillMaterializer.resolveTaskRelativeSubPath(
                                checkpoint.conversationId(), checkpoint.sessionId(), checkpoint.operNo())
                        : null;
        // 沙箱即使未开工具结果卸载，也需要同一任务目录来发布和回查阶段文件。
        Path artifactWorkDir = taskRootDir != null ? taskRootDir.resolve("work").normalize() : null;
        Path taskWorkDir = (properties.isToolOffloadEnabled() || readOnlyResume) ? artifactWorkDir : null;
        var scriptsBySkill = wsRoot != null && sandboxProperties.isEnforceOfficialValidationScript()
                ? SkillAssetIntegrityValidator.collectOfficialValidationScripts(definition.skills())
                : Map.<String, List<String>>of();

        // === 3. 反序列化工作流状态 ===
        WorkflowGuard guard = null;
        if (workflowSpec != null) {
            // 受控模式：spec 非空则 state 必非空（创建期成对落库）；防御性判空兜底
            WorkflowState workflowState =
                    deserializeNullableJson(checkpoint.workflowState(), WorkflowState.class);
            guard = new WorkflowGuard(workflowSpec, workflowState);
        }
        LOGGER.info("[智能体运行时] 开始装配执行环境 agent={} model={} currentStage={} sandboxActive={}"
                        + " readOnlyResume={} isResume={}",
                definition.id(), LogSupport.summary(definition.modelName()),
                guard != null ? guard.state().getCurrentStage() : "-",
                sandboxActive, readOnlyResume, checkpoint.externalResult() != null);
        // === 4. 构建/恢复 AgentState ===
        // 首次运行时为全新 state；恢复运行（如重试、中断恢复）时从 checkpoint 解码
        AgentState restored = stateCodec.decode(checkpoint.agentState(), checkpoint.sessionId());
        if (restored != null && checkpoint.externalResult() == null) {
            closePendingToolCallsForRecovery(restored, guard, objectMapper);
        }
        AgentState agentState = restored;
        if (agentState == null) {
            agentState =
                    AgentState.builder()
                            .userId("platform")
                            .sessionId(checkpoint.sessionId())
                            .build();
        }

        // === 5. 构建 RuntimeContext（AgentScope SDK 运行时上下文） ===
        // 注入自定义的 RuntimeExecutionContext，供平台工具（UpdateStageTool 等）访问执行元数据
        RuntimeContext runtimeContext =
                RuntimeContext.builder()
                        .userId("platform")
                        .sessionId(checkpoint.sessionId())
                        .agentState(agentState)
                        .put(AsyncServiceJobRegistry.class, registry)
                        .put(
                                RuntimeExecutionContext.class,
                                new RuntimeExecutionContext(
                                        checkpoint.sessionId(),
                                        checkpoint.runId(),
                                        guard,
                                        stateCodec,
                                        journalService,
                                        objectMapper,
                                        checkpoint.agentState(),
                                        artifactWorkDir,
                                        wsRoot,
                                        scriptsBySkill))
                        .build();

        // === 6. 注册平台内置工具 ===
        Toolkit toolkit = buildRuntimeToolkit(wsRoot);

        // === 7. 获取对话归属关系 ===
        // run 开始时取一次对话归属（final），供 MCP client per-request customizer 闭包捕获；
        // 直连 /sessions 与 debug run 无绑定，返回 null，留痕中 conversation_id 为空属正常。
        final String conversationId = executionCoordinator.findBoundConversationId(checkpoint.sessionId());
        // === 8. 连接 MCP 服务器 + 构建 HarnessAgent ===
        // try-with-resources 确保 MCP 连接和 agent 在结束后自动关闭
        try (ConnectedMcps ignored =
                        mcpClientFactory.connect(
                                definition.mcps(),
                                toolkit,
                                conversationId,
                                checkpoint.sessionId(),
                                checkpoint.runId());
                HarnessAgent agent =
                        buildAgent(
                                definition,
                                workflowSpec,
                                restored,
                                toolkit,
                                checkpoint.sessionId(),
                                checkpoint.runId(),
                                checkpoint.conversationId(),
                                checkpoint.operNo(),
                                taskRootDir,
                                taskRelativeSubPath,
                                taskWorkDir, scriptsBySkill, readOnlyResume)) {

            // === 9. agent 就绪回调 ===
            // agent 构建完成即注册到协调器，使 stop() 可通过 agent.interrupt() 触发 SDK 中断；
            // agent 生命周期由本 try-with-resources 管理，执行结束后自动关闭。
            onAgentReady.accept(agent);

            // === 10. 主轮次执行 ===
            // 首次消息：新 run 为 user 消息，恢复 run 为 tool_result 消息
            List<PlatformEvent> events = new ArrayList<>();
            TurnOutcome outcome = streamAgentTurn(agent, buildInitialMessages(checkpoint), runtimeContext, events);

            // === 11. WorkflowGuard 自动延续 ===
            // 每轮重新获取 Harness 的实际状态，终态也需要检查本阶段成功回执。
            AgentState currentState = agent.getDelegate().getAgentState(runtimeContext);
            int continuation = 0;
            // 自由模式（guard==null）不进入 continuation 循环：无阶段流转、无工具门控
            while (guard != null
                    && outcome.pending() == null
                    && outcome.asyncJob() == null
                    && !outcome.interrupted()
                    && !guard.canFinish(currentState)
                    && continuation < MAX_GUARD_CONTINUATIONS) {
                continuation++;
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("attempt", continuation);
                payload.put("error", guard.completionError(currentState));
                LOGGER.warn("[智能体运行时] 触发工作流未达终态自动延续 attempt={}/{} currentStage={} error={}",
                        continuation, MAX_GUARD_CONTINUATIONS, guard.state().getCurrentStage(),
                        LogSupport.summary(payload.get("error")));
                events.add(new PlatformEvent("WORKFLOW_GUARD_CONTINUATION", payload));
                outcome =
                        streamAgentTurn(
                                agent,
                                List.of(
                                        Msg.builder()
                                                .role(MsgRole.USER)
                                                .name("workflow_guard")
                                                .textContent(buildContinuationPrompt(guard, currentState))
                                                .build()),
                                runtimeContext,
                                events);
                currentState = agent.getDelegate().getAgentState(runtimeContext);
            }

            // === 12. 根据执行结果组装 RuntimeResult ===
            AgentState finalState = currentState;

            // 12a. 用户中断：SDK 的 handleInterrupt 在 reconcile 悬挂 tool_use 后持久化状态并返回恢复消息
            // （GenerateReason.INTERRUPTED），流正常结束而非抛异常。此处识别该标记，按"已停止"处理：
            // DB 终态已由 stopSession 事务标记，直接返回，不再走 finish/fail 落库（避免覆盖 STOPPED）。
            if (outcome.interrupted()) {
                LOGGER.info(
                        "[智能体运行时] 运行已被用户中断，状态已恢复并终止 status={} currentStage={}",
                        RecordStatus.STOPPED,
                        guard != null ? guard.state().getCurrentStage() : "-");
                return new RuntimeResult(
                        RecordStatus.STOPPED,
                        outcome.output(),
                        stateCodec.encode(finalState, checkpoint.agentState()),
                        guard != null ? objectMapper.valueToTree(guard.state()) : objectMapper.nullNode(),
                        guard != null ? guard.state().getCurrentStage() : null,
                        null,
                        null,
                        List.copyOf(events));
            }

            if (outcome.asyncJob() != null) {
                LOGGER.info("[智能体运行时] 运行挂起等待异步作业 status={} tool={} currentStage={}",
                        RecordStatus.WAITING_ASYNC_JOB, outcome.asyncJob().toolName(), guard.state().getCurrentStage());
                return new RuntimeResult(RecordStatus.WAITING_ASYNC_JOB, null,
                        stateCodec.encode(finalState, checkpoint.agentState()), objectMapper.valueToTree(guard.state()),
                        guard.state().getCurrentStage(), null, null, List.copyOf(events), outcome.asyncJob());
            }

            // 12b. 等待人工交互：agent 调用了 request_human_input 工具，需外部确认后继续
            if (outcome.pending() != null) {
                LOGGER.info("[智能体运行时] 运行挂起等待人工交互 status={} tool={} currentStage={}",
                        RecordStatus.WAITING_HUMAN, outcome.pending().toolName(),
                        guard != null ? guard.state().getCurrentStage() : "-");
                return new RuntimeResult(
                        RecordStatus.WAITING_HUMAN,
                        null,
                        stateCodec.encode(finalState, checkpoint.agentState()),
                        guard != null ? objectMapper.valueToTree(guard.state()) : objectMapper.nullNode(),
                        guard != null ? guard.state().getCurrentStage() : null,
                        outcome.pending(),
                        null,
                        List.copyOf(events));
            }
            // 12c. 自动延续已用尽，仍未到终态或未满足终态准出要求。
            if (guard != null && !guard.canFinish(finalState)) {
                Map<String, Object> error = new LinkedHashMap<>(guard.completionError(finalState));
                error.put("continuation_attempts", continuation);
                LOGGER.warn("[智能体运行时] 自动延续已用尽仍未满足终态准出 status={} currentStage={} attempts={}",
                        RecordStatus.FAILED, guard.state().getCurrentStage(), continuation);
                return new RuntimeResult(
                        RecordStatus.FAILED,
                        null,
                        stateCodec.encode(finalState, checkpoint.agentState()),
                        objectMapper.valueToTree(guard.state()),
                        guard.state().getCurrentStage(),
                        null,
                        toJsonString(error),
                        List.copyOf(events));
            }

            // 12d. 正常完成
            JsonNode workflowStateJson =
                    guard != null ? objectMapper.valueToTree(guard.state()) : objectMapper.nullNode();
            String currentStage = guard != null ? guard.state().getCurrentStage() : null;
            LOGGER.info("[智能体运行时] 运行正常完成 status={} currentStage={} outputLen={}",
                    RecordStatus.SUCCEEDED, currentStage == null ? "-" : currentStage,
                    outcome.output() == null ? 0 : outcome.output().length());
            return new RuntimeResult(
                    RecordStatus.SUCCEEDED,
                    outcome.output(),
                    stateCodec.encode(finalState, checkpoint.agentState()),
                    workflowStateJson,
                    currentStage,
                    null,
                    null,
                    List.copyOf(events));
        }
        // try-with-resources 自动关闭：ConnectedMcps 断开 MCP 连接，HarnessAgent 释放 SDK 资源
    }

    /** 同步执行一次调试运行（跳过工作流与持久化检查点）。 */
    public String executeDebug(AgentDefinition definition, String runId, String prompt) {
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED);
        }
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new RuntimeInfoTool());
        RuntimeContext context =
                RuntimeContext.builder()
                        .userId("platform")
                        .sessionId("debug-" + runId)
                        .agentState(
                                AgentState.builder()
                                        .userId("platform")
                                        .sessionId("debug-" + runId)
                                        .build())
                        .build();
        // debug run 无真实对话/任务会话：使用 "debug-"+runId 作为隔离标识（对齐内网 sit 做法），
        // 便于留痕表中区分 debug 流量并隔离挂载目录。
        String debugId = "debug-" + runId;
        try (ConnectedMcps ignored =
                        mcpClientFactory.connect(
                                definition.mcps(), toolkit, null, debugId, runId);
                HarnessAgent agent = buildDebugAgent(definition, toolkit, debugId)) {
            List<AgentEvent> events = agent.streamEvents(prompt, context).collectList().block();
            String output = null;
            for (AgentEvent event : events == null ? List.<AgentEvent>of() : events) {
                if (event instanceof RequireExternalExecutionEvent) {
                    throw new IllegalStateException(
                            "Debug run paused for human input; use the session API");
                }
                if (event instanceof AgentResultEvent result) {
                    output = result.getResult().getTextContent();
                }
            }
            return output == null ? "" : output;
        }
    }

    /** 预检发生在建立运行上下文之前，审计失败不能覆盖资产缺失原因。 */
    private void auditAssetFailure(RuntimeCheckpoint checkpoint, IllegalStateException failure) {
        if (journalService == null) {
            return;
        }
        try {
            journalService.persistEvents(checkpoint.sessionId(), checkpoint.runId(),
                    List.of(new PlatformEvent("SKILL_ASSET_CHECK_FAILED", Map.of("message", failure.getMessage()))));
        } catch (RuntimeException exception) {
            LOGGER.warn("SKILL 预检失败审计未落库，run={}，异常类型={}",
                    checkpoint.runId(), exception.getClass().getSimpleName());
        }
    }

    /** 统一读取生效的沙箱工作根。 */
    private String workspaceRoot() {
        return SandboxWorkspacePathResolver.normalizeWorkspaceRoot(sandboxProperties.getWorkspaceRoot());
    }

    /** 构建平台内置运行时工具集。 */
    private Toolkit buildRuntimeToolkit(String sandboxWorkspaceRoot) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new UpdateStageTool());
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new RequestHumanInputTool());
        toolkit.registerAgentTool(new LoadPinnedSkillTool(skillRepository, sandboxWorkspaceRoot));
        // 环境时钟：事件理解等 agent 在涉及时效判断时自主调用，避免模型猜测日期。
        toolkit.registerAgentTool(new GetCurrentTimeTool());
        return toolkit;
    }

    /**
     * 恢复失败检查点时补齐历史中缺失回执的 tool_use（人工审核恢复不调用本方法）。
     * 对已被检查点确认生效的阶段推进/发布合成 SUCCESS，其余中断调用合成 ERROR。
     */
    static void closePendingToolCallsForRecovery(AgentState state, WorkflowGuard guard, ObjectMapper mapper) {
        if (state == null || state.getContext().isEmpty()) {
            return;
        }
        List<Msg> original = state.getContext();
        Set<String> resolvedIds = new LinkedHashSet<>();
        for (Msg message : original) {
            for (ToolResultBlock result : message.getContentBlocks(ToolResultBlock.class)) {
                if (result.getId() != null) {
                    resolvedIds.add(result.getId());
                }
            }
        }
        List<Msg> rebuilt = new ArrayList<>(original.size());
        int boundary = guard == null ? 0 : guard.state().getStageStartedAtContextIndex();
        int boundaryShift = 0;
        int index = 0;
        while (index < original.size()) {
            Msg message = original.get(index);
            rebuilt.add(message);
            index++;
            if (message.getRole() != MsgRole.ASSISTANT) {
                continue;
            }
            List<ToolUseBlock> pendingCalls = message.getContentBlocks(ToolUseBlock.class).stream()
                    .filter(call -> call.getId() != null && !resolvedIds.contains(call.getId()))
                    .toList();
            if (pendingCalls.isEmpty()) {
                continue;
            }
            while (index < original.size() && original.get(index).getRole() == MsgRole.TOOL) {
                rebuilt.add(original.get(index));
                index++;
            }
            String assistantName = message.getName() == null || message.getName().isBlank()
                    ? "platform" : message.getName();
            int insertedCount = 0;
            for (ToolUseBlock call : pendingCalls) {
                ToolResultBlock synthetic = buildRecoveryToolResult(call, guard, mapper);
                rebuilt.add(ToolResultMessageBuilder.buildToolResultMsg(synthetic, call, assistantName));
                resolvedIds.add(call.getId());
                insertedCount++;
            }
            if (guard != null && index < boundary) {
                boundaryShift += insertedCount;
            }
        }
        if (rebuilt.size() != original.size()) {
            List<Msg> mutable = state.contextMutable();
            mutable.clear();
            mutable.addAll(rebuilt);
            if (guard != null && boundaryShift > 0) {
                guard.state().setStageStartedAtContextIndex(boundary + boundaryShift);
            }
            LOGGER.warn("[智能体运行时] 恢复检查点时自动闭合 {} 个未完成工具调用 sessionId={}",
                    rebuilt.size() - original.size(), state.getSessionId());
        }
    }

    /** 根据检查点状态构造合成回执，确保已生效的阶段推进仍兼容 StageContextMiddleware 交接。 */
    private static ToolResultBlock buildRecoveryToolResult(
            ToolUseBlock call, WorkflowGuard guard, ObjectMapper mapper) {
        String name = call.getName();
        String requestedStage = ToolBatchSupport.argument(call, "stage_code").strip();
        Map<String, Object> payload = new LinkedHashMap<>();
        ToolResultState resultState;
        if (guard != null && "UpdateStage".equals(name)
                && guard.state().getCurrentStage().equals(requestedStage)) {
            payload.put("accepted", true);
            payload.put("current_stage", guard.state().getCurrentStage());
            payload.put("allowed_next", guard.allowedNext());
            payload.put("recovered_from_checkpoint", true);
            resultState = ToolResultState.SUCCESS;
        } else if (guard != null && "PublishStageResult".equals(name)
                && guard.state().getCompletedStageOutputs().contains(guard.state().getCurrentStage())
                && PublishStageResultTool.matchesCurrentStage(guard, requestedStage)) {
            payload.put("accepted", true);
            payload.put("stage_code", guard.state().getCurrentStage());
            payload.put("recovered_from_checkpoint", true);
            resultState = ToolResultState.SUCCESS;
        } else {
            payload.put("accepted", false);
            payload.put("error", "interrupted_before_completion");
            payload.put("message", "Previous run terminated before this tool call completed; "
                    + "re-run if still required.");
            resultState = ToolResultState.ERROR;
        }
        return ToolResultBlock.text(mapper.valueToTree(payload).toString())
                .withIdAndName(call.getId(), name)
                .withState(resultState);
    }

    /**
     * SDK 2.0.3 在调用入口会用自己的存储重设 RuntimeContext.agentState。
     * 每次受控执行使用独立内存存储，恢复时仅装载平台校验过的检查点，避免依赖上个副本的本地文件。
     */
    static InMemoryAgentStateStore workflowStore(AgentState restored) {
        InMemoryAgentStateStore store = new InMemoryAgentStateStore();
        if (restored != null) {
            store.save(restored.getUserId(), restored.getSessionId(), "agent_state", restored);
        }
        return store;
    }

    /** 只有处理器和本轮后续可达阶段都无需容器时，才允许只读恢复。 */
    boolean readOnlyResume(RuntimeCheckpoint checkpoint, WorkflowManifestValidator.WorkflowSpec spec) {
        var result = checkpoint == null ? null : checkpoint.externalResult();
        if (result == null || !result.fromAsyncJob() || spec == null || spec.stages() == null
                || result.checkpointCurrentStage() == null
                || registry.require(result.toolName()).requiresSandboxOnResume(result.checkpointCurrentStage())) {
            return false;
        }
        var containerTools = Set.of("execute", "write_file", "edit_file");
        var pending = new java.util.ArrayDeque<String>();
        var visited = new LinkedHashSet<String>();
        pending.add(result.checkpointCurrentStage());
        while (!pending.isEmpty()) {
            String code = pending.remove();
            if (!visited.add(code)) {
                continue;
            }
            var stage = spec.stages().get(code);
            // 旧检查点缺少阶段定义时保留原沙箱策略，避免错误降级为只读。
            if (stage == null || stage.exitRequires() == null || stage.exitRequires().tools() == null
                    || stage.next() == null || stage.next().stream().anyMatch(Objects::isNull)
                    || stage.exitRequires().tools().stream()
                            .anyMatch(tool -> tool == null || containerTools.contains(tool))) {
                return false;
            }
            pending.addAll(stage.next());
        }
        return true;
    }

    /** 装配标准会话使用的子智能体 HarnessAgent，并按工具白名单裁剪未审批内置工具。 */
    private HarnessAgent buildAgent(
            AgentDefinition definition,
            WorkflowManifestValidator.WorkflowSpec spec,
            AgentState restored,
            Toolkit toolkit,
            String sessionId,
            String runId,
            String conversationId,
            String operNo,
            Path taskRootDir,
            String taskRelativeSubPath,
            Path taskWorkDir, Map<String, List<String>> scriptsBySkill, boolean readOnlyResume) {
        boolean sandboxActive = sandboxProperties.isEnabled() && !readOnlyResume;
        registry.mount(toolkit, spec);
        // 自由模式移除 workflow 专属工具：guard 为 null 时这些工具必然 NPE，
        // 裁剪后模型无法误调，避免无效重试。buildRuntimeToolkit() 每次新建实例，remove 不影响其它会话。
        if (spec == null) {
            toolkit.removeTool("UpdateStage");
            toolkit.removeTool("PublishStageResult");
            toolkit.removeTool("RequestHumanInput");
        }
        boolean stageContext = spec != null && properties.isStageContextEnabled();
        boolean stageBudget = spec != null && properties.isStageBudgetEnabled();
        if (stageBudget && sandboxActive) {
            toolkit.registerAgentTool(new ReadStageInputTool());
        }
        if (stageContext) {
            toolkit.registerAgentTool(new ReadStageResultTool());
        }
        boolean offloadActive = properties.isToolOffloadEnabled() && taskWorkDir != null;
        if (offloadActive) {
            registerTaskWorkspaceTools(toolkit, taskWorkDir);
        }
        Set<String> allowedTools = new LinkedHashSet<>(toolkit.getToolNames());
        HarnessAgent.Builder builder =
                HarnessAgent.builder()
                        .agentId(definition.id())
                        .name(definition.name())
                        .sysPrompt(
                                buildSystemPrompt(
                                        definition,
                                        spec,
                                        sessionId,
                                        runId,
                                        offloadActive,
                                        sandboxActive,
                                        readOnlyResume))
                        .model(buildChatModel(definition))
                        .toolkit(toolkit)
                        .permissionContext(buildWorkflowPermissionContext(sandboxActive, readOnlyResume))
                        .maxIters(definition.maxIterations())
                        .enablePendingToolRecovery(false)
                        .disableDynamicSkills()
                        .disableDefaultWorkspaceSkills()
                        .disableMemoryTools()
                        .disableMemoryHooks()
                        .disableTranscript()
                        .disableSessionPersistence()
                        .disableWorkspaceContext()
                        .disableAtPathExpansion()
                        .disableSubagents()
                        .disableDynamicSubagents()
                        .disableToolsConfig()
                        .disableCompaction()
                        .disableToolResultEviction();
        if (spec != null) {
            builder.stateStore(workflowStore(restored));
            SandboxScriptGuardMiddleware scripts =
                    sandboxActive && sandboxProperties.isEnforceOfficialValidationScript()
                            ? new SandboxScriptGuardMiddleware(workspaceRoot(), scriptsBySkill)
                            : null;
            builder.middleware(new WorkflowGateMiddleware(scripts));
            if (scripts != null) {
                builder.middleware(scripts);
            }
        }
        if (stageContext) {
            builder.middleware(new StageContextMiddleware(Math.max(0, properties.getStageContextDataChars())));
        }
        if (offloadActive) {
            builder.middleware(
                    new StructuredToolResultOffloadMiddleware(
                            taskWorkDir,
                            objectMapper,
                            properties.getToolOffloadMaxChars(),
                            properties.getToolOffloadMaxArrayItems(),
                            properties.getToolOffloadPreviewItems(), registry.names()));
        }
        if (stageBudget) {
            String model = definition.modelName();
            String effective = model == null || model.isBlank() ? properties.getLlmModel() : model.strip();
            builder.middleware(new StageBudgetMiddleware(properties.getStageModelBudgets().get(effective)));
        }
        if (sandboxActive) {
            builder.filesystem(
                    buildSandboxFilesystemSpec(
                            taskRootDir,
                            taskRelativeSubPath,
                            sessionId,
                            conversationId,
                            operNo,
                            definition.id(),
                            definition.name(),
                            SkillAssetIntegrityValidator.collectContainerProbeFiles(definition.skills()),
                            sandboxProperties.isStrictAssetCheck()));
        } else if (offloadActive || readOnlyResume) {
            // 复用 AgentScope 原生 LocalFilesystemSpec(SANDBOXED)，将 project 与 workspace 严格锁死在当前任务 work/，
            // 禁用 shell，并仅在白名单放行只读检索工具（read_file/grep_files/glob_files/list_files）。
            builder.workspace(taskWorkDir)
                    .filesystem(
                            new LocalFilesystemSpec()
                                    .mode(LocalFsMode.SANDBOXED)
                                    .project(taskWorkDir)
                                    .projectWritable(false))
                    .disableShellTool();
            allowedTools.addAll(TaskWorkspaceToolSupport.NATIVE_READONLY_FS_TOOLS);
        } else {
            builder.disableFilesystemTools().disableShellTool();
        }
        HarnessAgent agent = builder.build();
        
        // 调试日志：打印工具列表
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("HarnessAgent 构建完成，可用工具：{}", agent.getToolkit().getToolNames());
        }
        
        removeUnapprovedHarnessTools(agent, allowedTools, sandboxActive);
        
        // 调试日志：打印过滤后的工具列表
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("过滤后可用工具：{}", agent.getToolkit().getToolNames());
        }
        
        return agent;
    }

    /** 向子智能体注册路径受限在当前任务 {@code work/} 目录内的结构化 JSON 分页与排查台账核对工具。 */
    private void registerTaskWorkspaceTools(Toolkit toolkit, Path taskWorkDir) {
        TaskWorkspaceDataService dataService = new TaskWorkspaceDataService(objectMapper);
        toolkit.registerAgentTool(new TaskListWorkFilesTool(taskWorkDir, dataService, objectMapper));
        toolkit.registerAgentTool(new TaskReadJsonPageTool(taskWorkDir, dataService, objectMapper));
        toolkit.registerAgentTool(new TaskFilterJsonTool(taskWorkDir, dataService, objectMapper));
        toolkit.registerAgentTool(
                new TaskRecordScreeningDecisionsTool(taskWorkDir, dataService, objectMapper));
        toolkit.registerAgentTool(
                new TaskVerifyScreeningLedgerTool(taskWorkDir, dataService, objectMapper));
    }

    /**
     * 构建工作流权限上下文，按配置项 {@code platform.runtime-auto-allow-tools} 放行受控写工具，
     * 避免在运行时代码中硬编码具体业务工具名。
     */
    private PermissionContextState buildWorkflowPermissionContext(boolean sandboxActive, boolean readOnlyResume) {
        PermissionContextState.Builder builder = PermissionContextState.builder();
        List<String> autoAllowTools = properties.getRuntimeAutoAllowTools();
        if (autoAllowTools != null) {
            for (String toolName : autoAllowTools) {
                if (toolName != null && !toolName.isBlank()) {
                    String trimmed = toolName.trim();
                    builder.addAllowRule(
                            trimmed,
                            new PermissionRule(
                                    trimmed,
                                    null,
                                    PermissionBehavior.ALLOW,
                                    "workflow-guard"));
                }
            }
        }
        // 子智能体开启容器沙箱时，放行容器内全部受隔离的文件与命令工具（主智能体绝不进入此路径）。
        if (sandboxActive) {
            for (String sandboxTool : SANDBOX_BUILTIN_TOOLS) {
                builder.addAllowRule(
                        sandboxTool,
                        new PermissionRule(
                                sandboxTool,
                                null,
                                PermissionBehavior.ALLOW,
                                "subagent-sandbox"));
            }
        } else if (properties.isToolOffloadEnabled() || readOnlyResume) {
            for (String roTool : TaskWorkspaceToolSupport.NATIVE_READONLY_FS_TOOLS) {
                builder.addAllowRule(
                        roTool,
                        new PermissionRule(
                                roTool,
                                null,
                                PermissionBehavior.ALLOW,
                                "task-workspace-readonly"));
            }
        }
        return builder.build();
    }

    /** 装配调试运行使用的 HarnessAgent。 */
    private HarnessAgent buildDebugAgent(
            AgentDefinition definition, Toolkit toolkit, String debugId) {
        Set<String> allowedTools = new LinkedHashSet<>(toolkit.getToolNames());
        HarnessAgent.Builder builder =
                HarnessAgent.builder()
                        .agentId(definition.id() + "-debug")
                        .name(definition.name())
                        .sysPrompt(
                                definition.systemPrompt()
                                        + "\n"
                                        + "This is a debug run. Use GetRuntimeInfo when runtime"
                                        + " metadata is needed.")
                        .model(buildChatModel(definition))
                        .toolkit(toolkit)
                        .maxIters(definition.maxIterations())
                        .enablePendingToolRecovery(false)
                        .disableDynamicSkills()
                        .disableDefaultWorkspaceSkills()
                        .disableMemoryTools()
                        .disableMemoryHooks()
                        .disableTranscript()
                        .disableSessionPersistence()
                        .disableWorkspaceContext()
                        .disableAtPathExpansion()
                        .disableSubagents()
                        .disableDynamicSubagents()
                        .disableToolsConfig()
                        .disableCompaction()
                        .disableToolResultEviction();
        if (sandboxProperties.isEnabled()) {
            Path debugTaskRoot = skillMaterializer.resolveTaskRootDir(debugId, debugId, null);
            String debugSubPath =
                    skillMaterializer.resolveTaskRelativeSubPath(debugId, debugId, null);
            builder.filesystem(
                    buildSandboxFilesystemSpec(
                            debugTaskRoot,
                            debugSubPath,
                            debugId,
                            debugId,
                            null,
                            definition.id(),
                            definition.name(),
                            List.of(),
                            false));
        } else {
            builder.disableFilesystemTools().disableShellTool();
        }
        HarnessAgent agent = builder.build();
        removeUnapprovedHarnessTools(agent, allowedTools, sandboxProperties.isEnabled());
        return agent;
    }

    /**
     * 根据 SandboxProperties 构建子智能体专属 OpenSandbox 文件系统规格（对齐内网 BatchSandbox {@code volumes} 规范）。
     *
     * <p>支持动态占位符替换（{@code {taskRootDir}}、{@code {taskSubPath}}、{@code {operNo}}、{@code {conversationId}}、
     * {@code {sessionId}}），自动跳过不完整或残留未解析占位符的卷，并对非只读卷安全预建宿主机目录；
     * 存在有效 {@code volumes} 挂载时自动剔除互斥的 {@code poolRef} 扩展参数。
     */
    OpenSandboxFilesystemSpec buildSandboxFilesystemSpec(
            Path taskRootDir,
            String taskRelativeSubPath,
            String sessionId,
            String conversationId,
            String operNo,
            String agentName) {
        return buildSandboxFilesystemSpec(
                taskRootDir, taskRelativeSubPath, sessionId, conversationId,
                operNo, null, agentName, List.of(), false);
    }

    /** 兼容旧调用入口（未传入 {@code agentId} 时按探针清单构建沙箱规格）。 */
    OpenSandboxFilesystemSpec buildSandboxFilesystemSpec(
            Path taskRootDir, String taskRelativeSubPath, String sessionId, String conversationId,
            String operNo, String agentName, List<String> requiredWorkspaceFiles, boolean verifyMountedWorkspace) {
        return buildSandboxFilesystemSpec(
                taskRootDir, taskRelativeSubPath, sessionId, conversationId,
                operNo, null, agentName, requiredWorkspaceFiles, verifyMountedWorkspace);
    }

    /** 为物化后的正式任务固化探针清单与合规元数据标签（同步记录 {@code agent_id}，并清洗非 ASCII 展示名）。 */
    OpenSandboxFilesystemSpec buildSandboxFilesystemSpec(
            Path taskRootDir,
            String taskRelativeSubPath,
            String sessionId,
            String conversationId,
            String operNo,
            String agentId,
            String agentName,
            List<String> requiredWorkspaceFiles,
            boolean verifyMountedWorkspace) {
        String wsRoot = workspaceRoot();
        OpenSandboxFilesystemSpec spec = new OpenSandboxFilesystemSpec();
        spec.getOptions().setDomain(sandboxProperties.getDomain());
        spec.getOptions().setProtocol(sandboxProperties.getProtocol());
        spec.getOptions().setWorkspaceRoot(wsRoot);
        spec.getOptions().setRequiredWorkspaceFiles(List.copyOf(requiredWorkspaceFiles));
        spec.getOptions().setVerifyMountedWorkspace(verifyMountedWorkspace);
        if (sandboxProperties.getImage() != null && !sandboxProperties.getImage().isBlank()) {
            spec.getOptions().setImage(sandboxProperties.getImage().trim());
        }
        if (sandboxProperties.getApiKey() != null && !sandboxProperties.getApiKey().isBlank()) {
            spec.getOptions().setApiKey(sandboxProperties.getApiKey().trim());
        }
        spec.getOptions().setUseServerProxy(sandboxProperties.isUseServerProxy());
        Map<String, String> rawMetadata = new LinkedHashMap<>();
        if (sessionId != null && !sessionId.isBlank()) {
            rawMetadata.put("session_id", sessionId);
        }
        if (conversationId != null && !conversationId.isBlank()) {
            rawMetadata.put("conversation_id", conversationId);
        }
        if (operNo != null && !operNo.isBlank()) {
            rawMetadata.put("oper_no", operNo);
        }
        String sanitizedAgentId = OpenSandboxSandbox.sanitizeMetadataLabelValue(agentId);
        if (sanitizedAgentId != null) {
            rawMetadata.put("agent_id", sanitizedAgentId);
        }
        if (agentName != null && !agentName.isBlank()) {
            String trimmedName = agentName.trim();
            String sanitizedAgentName = OpenSandboxSandbox.sanitizeMetadataLabelValue(trimmedName);
            // 非 ASCII 展示名清洗后可能丢失语义，若存在合规 ASCII agent_id 则优先以 agent_id 兜底提升标签可读性
            if (sanitizedAgentId != null && !trimmedName.equals(sanitizedAgentName)) {
                rawMetadata.put("agent_name", sanitizedAgentId);
            } else if (sanitizedAgentName != null) {
                rawMetadata.put("agent_name", sanitizedAgentName);
            }
        }
        Map<String, String> metadata = OpenSandboxSandbox.sanitizeMetadataLabels(rawMetadata);
        if (!metadata.isEmpty()) {
            spec.getOptions().setMetadata(metadata);
        }

        List<VolumeMount> resolvedVolumes =
                resolveSandboxVolumes(
                        sandboxProperties.getVolumes(),
                        taskRootDir,
                        taskRelativeSubPath,
                        sessionId,
                        conversationId,
                        operNo);
        SandboxWorkspacePathResolver.validateTaskMountAlignment(wsRoot, resolvedVolumes);
        if (!resolvedVolumes.isEmpty()) {
            spec.getOptions().setVolumes(resolvedVolumes);
        }

        // 池化模式（poolRef）与 BatchSandbox volumes 挂载互斥：存在任意有效卷挂载时自动剔除 poolRef
        if (sandboxProperties.getExtensions() != null && !sandboxProperties.getExtensions().isEmpty()) {
            boolean hasVolumes = !resolvedVolumes.isEmpty();
            Map<String, String> filteredExt = new LinkedHashMap<>();
            sandboxProperties.getExtensions().forEach(
                    (k, v) -> {
                        if (k == null || k.isBlank() || v == null || v.isBlank()) {
                            return;
                        }
                        if (hasVolumes && "poolRef".equalsIgnoreCase(k.trim())) {
                            LOGGER.warn(
                                    "[SANDBOX] 检测到 volumes 挂载，自动剔除互斥的 poolRef={} 扩展参数以兼容 BatchSandbox",
                                    v.trim());
                            return;
                        }
                        filteredExt.put(k.trim(), v.trim());
                    });
            if (!filteredExt.isEmpty()) {
                spec.getOptions().setExtensions(filteredExt);
            }
        }

        if (journalService != null && sessionId != null && !sessionId.isBlank()) {
            spec.getOptions()
                    .setOnSandboxCreated(
                            sandboxId -> journalService.updateSandboxId(sessionId, sandboxId));
            spec.getOptions()
                    .setOnSandboxDestroyed(
                            sandboxId -> journalService.clearSandboxId(sessionId, sandboxId));
        }
        // 注入沙箱就绪回调：记录 OpenSandboxSandbox 引用，供心跳续期使用
        spec.getOptions()
                .setOnSandboxReady(
                        sandbox -> {
                            trackSandbox(sessionId, sandbox);
                            LOGGER.info(
                                    "[沙箱] 沙箱就绪并登记心跳续期 sandboxId={}",
                                    sandbox.getSandboxState().getSandboxId());
                        });

        LOGGER.info(
                "[SANDBOX] 装配子智能体沙箱规格: session={}, domain={}, image={}, volumes={}, workspaceRoot={}",
                sessionId,
                spec.getOptions().getDomain(),
                spec.getOptions().getImage(),
                resolvedVolumes,
                wsRoot);
        spec.setIsolationScope(IsolationScope.SESSION);
        return spec;
    }

    /** 解析并展开配置中的存储卷占位符，跳过不完整或残留未解析占位符的条目，并为非只读卷预建宿主机目录。 */
    private List<VolumeMount> resolveSandboxVolumes(
            List<VolumeMount> configuredVolumes,
            Path taskRootDir,
            String taskRelativeSubPath,
            String sessionId,
            String conversationId,
            String operNo) {
        if (configuredVolumes == null || configuredVolumes.isEmpty()) {
            return List.of();
        }
        String taskRootStr =
                taskRootDir != null ? taskRootDir.toAbsolutePath().normalize().toString() : null;
        List<VolumeMount> resolvedList = new ArrayList<>();
        for (VolumeMount raw : configuredVolumes) {
            if (raw == null) {
                continue;
            }
            VolumeMount vm = raw.copy();
            vm.setMountPath(
                    replaceVolumePlaceholders(
                            vm.getMountPath(),
                            taskRootStr,
                            taskRelativeSubPath,
                            operNo,
                            conversationId,
                            sessionId));
            vm.setSubPath(
                    replaceVolumePlaceholders(
                            vm.getSubPath(),
                            taskRootStr,
                            taskRelativeSubPath,
                            operNo,
                            conversationId,
                            sessionId));
            vm.setHostPath(
                    replaceVolumePlaceholders(
                            vm.getHostPath(),
                            taskRootStr,
                            taskRelativeSubPath,
                            operNo,
                            conversationId,
                            sessionId));

            if (hasUnresolvedPlaceholder(vm.getMountPath())
                    || hasUnresolvedPlaceholder(vm.getSubPath())
                    || hasUnresolvedPlaceholder(vm.getHostPath())) {
                LOGGER.warn("[SANDBOX] 跳过包含未解析占位符的存储卷挂载配置: {}", vm);
                continue;
            }
            if (!vm.hasMountSpec()) {
                LOGGER.warn("[SANDBOX] 跳过配置不完整的存储卷挂载定义: {}", vm);
                continue;
            }
            if (!vm.isReadOnly()) {
                skillMaterializer.ensureHostDirectoryForVolume(vm);
            }
            resolvedList.add(vm);
        }
        return resolvedList;
    }

    /** 替换单条路径字符串中的动态会话/任务占位符。 */
    private static String replaceVolumePlaceholders(
            String template,
            String taskRootDir,
            String taskSubPath,
            String operNo,
            String conversationId,
            String sessionId) {
        if (template == null || template.isBlank()) {
            return template;
        }
        String result = template;
        if (taskRootDir != null && !taskRootDir.isBlank()) {
            result = result.replace("{taskRootDir}", taskRootDir);
        }
        if (taskSubPath != null && !taskSubPath.isBlank()) {
            result = result.replace("{taskSubPath}", taskSubPath);
        }
        if (operNo != null && !operNo.isBlank()) {
            result = result.replace("{operNo}", operNo);
        }
        if (conversationId != null && !conversationId.isBlank()) {
            result = result.replace("{conversationId}", conversationId);
        }
        if (sessionId != null && !sessionId.isBlank()) {
            result = result.replace("{sessionId}", sessionId);
        }
        return result;
    }

    /** 判断路径中是否仍残留未替换的 {@code {...}} 占位符。 */
    private static boolean hasUnresolvedPlaceholder(String value) {
        return value != null && UNRESOLVED_PLACEHOLDER_PATTERN.matcher(value).find();
    }

    /** 移除未经审批的 Harness 内置工具（开启沙箱时保留受控文件与命令工具）。 */
    private void removeUnapprovedHarnessTools(HarnessAgent agent, Set<String> allowedTools,
            boolean sandboxActive) {
        if (sandboxActive) {
            allowedTools = new LinkedHashSet<>(allowedTools);
            allowedTools.addAll(SANDBOX_BUILTIN_TOOLS);
        }

        Set<String> finalAllowedTools = allowedTools;
        List<String> unapproved =
                agent.getToolkit().getToolNames().stream()
                        .filter(name -> !finalAllowedTools.contains(name))
                        .toList();
        unapproved.forEach(agent.getToolkit()::removeTool);
    }

    /** 根据智能体定义构造 OpenAI 兼容聊天模型实例，并从 ThreadLocal 透传 x-session-id。 */
    private OpenAIChatModel buildChatModel(AgentDefinition definition) {
        return OpenAIModelFactory.create(
                properties, definition.modelName(), definition.temperature(), true,
                com.hzbank.risk.newsagent.util.LlmSessionContext.get());
    }

    /** 根据检查点构造首轮发送给模型的输入消息（新任务为用户消息，人工恢复为工具结果消息）。 */
    private List<Msg> buildInitialMessages(RuntimeCheckpoint checkpoint) {
        if (checkpoint.externalResult() == null) {
            return List.of(
                    Msg.builder()
                            .role(MsgRole.USER)
                            .name(MessageRoles.USER)
                            .textContent(checkpoint.inputText())
                            .build());
        }
        ToolResultBlock result =
                ToolResultBlock.builder()
                        .id(checkpoint.externalResult().toolCallId())
                        .name(checkpoint.externalResult().toolName())
                        .output(
                                TextBlock.builder()
                                        .text(checkpoint.externalResult().response().toString())
                                        .build())
                        .state(ToolResultState.SUCCESS)
                        .build();
        return List.of(Msg.builder().role(MsgRole.TOOL).content(result).build());
    }

    /**
     * 消费一轮 AgentScope 流式事件并汇总输出、待人工交互项及中断状态。
     *
     * <p>上游网关在首个事件之前遇到瞬时断连时有限重试。已产出事件后断连直接抛出，以免重复执行工具。
     *
     * <p>用户中断由 SDK 内部驱动（{@code InterruptControl}），触发后 SDK 走 {@code handleInterrupt}
     * 恢复流程并以 {@link io.agentscope.core.message.GenerateReason#INTERRUPTED} 标记最终消息返回，
     * 流正常结束而非抛异常，故此处通过该标记识别"被停止"。
     */
    private TurnOutcome streamAgentTurn(
            HarnessAgent agent,
            List<Msg> messages,
            RuntimeContext context,
            List<PlatformEvent> events) {
        RuntimeExecutionContext execution = context.get(RuntimeExecutionContext.class);
        String sessionId = execution.sessionId();
        String runId = execution.runId();
        long turnStart = System.nanoTime();
        AtomicBoolean started = new AtomicBoolean(false);
        List<AgentEvent> sdkEvents =
                journalEvents(
                                agent.streamEvents(messages, context),
                                sessionId,
                                runId)
                        .doOnNext(unused -> started.set(true))
                        // 排除 InterruptedException：stop 触发的中断不是瞬时网络错误，不可重试
                        // （SDK 正常路径下中断经 handleInterrupt 转为成功完成，此分支仅作防御兜底）。
                        .retryWhen(
                                Retry.backoff(STREAM_MAX_RETRIES,
                                        Duration.ofSeconds(STREAM_RETRY_INITIAL_DELAY_SECONDS))
                                        .maxBackoff(Duration.ofSeconds(STREAM_RETRY_MAX_DELAY_SECONDS))
                                        .filter(throwable -> !started.get()
                                                && !(throwable instanceof InterruptedException)
                                                && isTransientNetworkError(throwable))
                                        .doBeforeRetry(
                                                retrySignal ->
                                                        LOGGER.warn(
                                                                "[智能体运行时] 模型流式调用遇瞬时网络/限流异常，"
                                                                        + "准备第 {}/{} 次重试 error={}",
                                                                retrySignal.totalRetries() + 1,
                                                                STREAM_MAX_RETRIES,
                                                                LogSupport.error(retrySignal.failure()))))
                        .collectList()
                        .block();
        String output = null;
        PendingInteraction pending = null;
        PendingAsyncJob asyncJob = null;
        boolean interrupted = false;
        boolean sawToolCallStart = false;
        int modelCalls = 0;
        ExceedMaxItersEvent maxItersExceeded = null;
        for (AgentEvent event : sdkEvents == null ? List.<AgentEvent>of() : sdkEvents) {
            if (event.getType().name().equals("MODEL_CALL_START")) {
                modelCalls++;
            } else if (event instanceof AgentResultEvent resultEvent) {
                output = resultEvent.getResult().getTextContent();
                // SDK 在用户中断时以 GenerateReason.INTERRUPTED 返回恢复消息，据此识别"已停止"
                if (resultEvent.getResult().getGenerateReason()
                        == GenerateReason.INTERRUPTED) {
                    interrupted = true;
                }
            } else if (event instanceof ToolCallStartEvent) {
                sawToolCallStart = true;
            } else if (event instanceof ExceedMaxItersEvent exceeded) {
                maxItersExceeded = exceeded;
            } else if (event instanceof RequireExternalExecutionEvent requireEvent
                    && !requireEvent.getToolCalls().isEmpty()) {
                ToolUseBlock call = requireEvent.getToolCalls().get(0);
                // 保留历史人工表单取首项的行为。异步调用不得和其它外部回执共用检查点。
                boolean humanOnly = requireEvent.getToolCalls().stream()
                        .allMatch(tool -> "RequestHumanInput".equals(tool.getName()));
                if (asyncJob != null || (!humanOnly && (pending != null || requireEvent.getToolCalls().size() != 1))) {
                    throw new IllegalStateException("Only one async call per checkpoint is supported");
                }
                if (!"RequestHumanInput".equals(call.getName())) {
                    registry.require(call.getName());
                    if (!agent.getToolkit().getToolNames().contains(call.getName())) {
                        throw new IllegalStateException("External tool is not mounted");
                    }
                    asyncJob = new PendingAsyncJob(requireEvent.getReplyId(), call.getId(),
                            call.getName(), objectMapper.valueToTree(call.getInput()));
                    continue;
                }
                pending =
                        new PendingInteraction(
                                requireEvent.getReplyId(),
                                call.getId(),
                                call.getName(),
                                humanInteractionContracts.normalizeForPersistence(
                                        new LinkedHashMap<>(call.getInput())));
            }
        }
        // 轮次以工具调用结束、却没有最终文本回复、也不是等待人工输入：说明模型生成了 tool-call
        // 但本轮迭代预算已耗尽，框架未派发该工具（典型场景：终端落库工具被静默丢弃）。
        // 此处显式记录 ERROR 并落到审计事件，避免再次无声丢失落库调用。
        if (sawToolCallStart && output == null && pending == null && asyncJob == null) {
            Map<String, Object> truncation = new LinkedHashMap<>();
            truncation.put(
                    "reason",
                    maxItersExceeded != null
                            ? "max_iterations_exhausted"
                            : "tool_call_turn_without_final_reply");
            truncation.put("model_calls_in_turn", modelCalls);
            if (maxItersExceeded != null) {
                truncation.put("max_iters", maxItersExceeded.getMaxIters());
                truncation.put("current_iter", maxItersExceeded.getCurrentIter());
            }
            events.add(new PlatformEvent("TOOL_CALL_TURN_TRUNCATED", truncation));
            LOGGER.error(
                    ErrorMessages.TURN_ENDED_ON_UNDISPATCHED_TOOL_CALL
                            + " session={}, run={}, reason={}, model_calls_in_turn={}"
                            + (maxItersExceeded != null
                                    ? ", max_iters={}, current_iter={}"
                                    : ""),
                    sessionId,
                    runId,
                    truncation.get("reason"),
                    modelCalls,
                    maxItersExceeded != null ? maxItersExceeded.getMaxIters() : "",
                    maxItersExceeded != null ? maxItersExceeded.getCurrentIter() : "");
        }
        LOGGER.info("[智能体运行时] 轮次流式执行完成 modelCalls={} eventCount={} hasPendingHuman={} hasAsyncJob={}"
                        + " interrupted={} costMs={}",
                modelCalls, sdkEvents == null ? 0 : sdkEvents.size(), pending != null, asyncJob != null,
                interrupted, LogSupport.costMs(turnStart));
        return new TurnOutcome(output, pending, asyncJob, interrupted);
    }

    /**
     * 【响应式事件流消费 | Reactor Flux<AgentEvent>】
     * 按批次缓冲 SDK 事件流，合并连续文本增量并持久化到运行事件表。
     */
    Flux<AgentEvent> journalEvents(Flux<AgentEvent> source, String sessionId, String runId) {
        return source.bufferTimeout(
                        RuntimeLimits.DEFAULT_MODEL_ITERATIONS,
                        Duration.ofMillis(RuntimeLimits.MODEL_TIMEOUT_SECONDS))
                .doOnNext(
                        batch -> {
                            List<PlatformEvent> updates = new ArrayList<>();
                            for (AgentEvent event : batch) {
                                // 仅保留模型推理文本(Thinking/Text)、工具起止状态及关键控制事件；
                                // 剔除逐字 TOOL_CALL_DELTA / TOOL_RESULT_*_DELTA 大体积碎片，避免单次运行产生数万条无效日志。
                                if (event instanceof ThinkingBlockDeltaEvent
                                        || event instanceof TextBlockDeltaEvent
                                        || event instanceof ToolCallStartEvent
                                        || event instanceof ToolResultEndEvent
                                        || event.getType().name().equals("MODEL_CALL_START")
                                        || event instanceof ModelCallEndEvent
                                        || event instanceof AgentResultEvent
                                        || event instanceof RequireExternalExecutionEvent) {
                                    PlatformEvent update = normalizeAgentEvent(event);
                                    if ((event instanceof TextBlockDeltaEvent
                                                    || event instanceof ThinkingBlockDeltaEvent)
                                            && !updates.isEmpty()) {
                                        PlatformEvent previous = updates.get(updates.size() - 1);
                                        if (previous.type().equals(update.type())
                                                && Objects.equals(
                                                        previous.payload().get("block_id"),
                                                        update.payload().get("block_id"))
                                                && Objects.equals(
                                                        previous.payload().get("reply_id"),
                                                        update.payload().get("reply_id"))) {
                                            previous.payload()
                                                    .put(
                                                            "text",
                                                            previous.payload()
                                                                            .get("text")
                                                                            .toString()
                                                                    + update.payload().get("text"));
                                            continue;
                                        }
                                    }
                                    updates.add(update);
                                }
                            }
                            if (!updates.isEmpty()) {
                                journalService.persistEvents(sessionId, runId, updates);
                            }
                        })
                .flatMapIterable(batch -> batch);
    }

    /** 将 AgentScope SDK 事件归一化为平台可持久化的事件结构。 */
    private PlatformEvent normalizeAgentEvent(AgentEvent event) {
        String type = event.getType().name();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sdk_event_type", event.getType().name());
        payload.put("event_id", event.getId());
        payload.put("source", event.getSource());
        if (event instanceof ThinkingBlockDeltaEvent delta) {
            payload.put("block_id", delta.getBlockId());
            payload.put("reply_id", delta.getReplyId());
            payload.put("text", delta.getDelta());
        } else if (event instanceof TextBlockDeltaEvent delta) {
            payload.put("block_id", delta.getBlockId());
            payload.put("reply_id", delta.getReplyId());
            payload.put("text", delta.getDelta());
        } else if (event instanceof ToolCallDeltaEvent tool) {
            payload.put("tool_call_id", tool.getToolCallId());
            payload.put("tool_name", tool.getToolCallName());
            payload.put("delta", tool.getDelta());
        } else if (event instanceof ToolResultTextDeltaEvent tool) {
            payload.put("tool_call_id", tool.getToolCallId());
            payload.put("tool_name", tool.getToolCallName());
            payload.put("delta", tool.getDelta());
        } else if (event instanceof ToolResultDataDeltaEvent tool) {
            payload.put("tool_call_id", tool.getToolCallId());
            payload.put("tool_name", tool.getToolCallName());
            payload.put("data", tool.getData());
        } else if (event instanceof ToolCallStartEvent tool) {
            payload.put("tool_call_id", tool.getToolCallId());
            payload.put("tool_name", tool.getToolCallName());
        } else if (event instanceof ToolResultEndEvent tool) {
            payload.put("tool_call_id", tool.getToolCallId());
            payload.put("tool_name", tool.getToolCallName());
            payload.put("state", tool.getState().name());
        } else if (event instanceof ModelCallEndEvent end) {
            payload.put("reply_id", end.getReplyId());
            if (end.getUsage() != null) {
                payload.put("input_tokens", end.getUsage().getInputTokens());
                payload.put("output_tokens", end.getUsage().getOutputTokens());
                payload.put("cached_tokens", end.getUsage().getCachedTokens());
            }
        } else if (event instanceof AgentResultEvent result) {
            type = "FINAL_MESSAGE";
            payload.put("text", result.getResult().getTextContent());
        } else if (event instanceof RequireExternalExecutionEvent require) {
            payload.put("reply_id", require.getReplyId());
            payload.put(
                    "tool_calls",
                    require.getToolCalls().stream()
                            .map(call -> Map.of("id", call.getId(), "name", call.getName()))
                            .toList());
        }
        return new PlatformEvent(type, payload);
    }

    /** 组装智能体运行时系统提示词（包含会话上下文、总控 SKILL 与能力 SKILL 目录）。 */
    String buildSystemPrompt(
            AgentDefinition definition,
            WorkflowManifestValidator.WorkflowSpec spec,
            String sessionId,
            String runId,
            boolean offloadActive,
            boolean sandboxActive) {
        return buildSystemPrompt(definition, spec, sessionId, runId, offloadActive, sandboxActive, false);
    }

    /** 透传只读恢复模式，确保未启用工具卸载时仍说明文件根目录。 */
    String buildSystemPrompt(
            AgentDefinition definition,
            WorkflowManifestValidator.WorkflowSpec spec,
            String sessionId,
            String runId,
            boolean offloadActive,
            boolean sandboxActive,
            boolean readOnlyResume) {
        SkillPackage orchestrator =
                definition.skills().stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .findFirst()
                        .orElseThrow();
        StringBuilder sb = new StringBuilder(definition.systemPrompt());
        // 告知模型当前会话 id：调用任何工具时都将其作为 sessionId 参数回传，MCP server 透传到
        // 平台 REST body，供 McpToolInvokeAspect 留痕溯源（外部 MCP server 不透传 HTTP header，
        // tool arguments 是唯一可靠通道）。
        sb.append("\n\n<runtime-context>\ncurrent_session_id: ")
                .append(sessionId == null ? "" : sessionId)
                .append("\nWhen calling ANY tool, ALWAYS include this value as the \"sessionId\" argument "
                        + "in the tool call parameters.\n");
        if (offloadActive) {
            sb.append(
                    "Large tool outputs are automatically saved as formatted JSON under your isolated "
                            + "task work directory (tool_results/...) and replaced with a compact summary "
                            + "containing file_ref, array counts, and sample_items.\n"
                            + "Whenever a tool output has \"offloaded\": true, NEVER draw conclusions from "
                            + "sample_items alone. "
                            + "For task_read_json_page, pass file_ref relative to work/ without the work/ prefix.\n"
                            + "Use task_read_json_page(file_ref, array_path, offset, limit) to iterate "
                            + "through ALL records page by page "
                            + "(or task_filter_json / read_file), record every item's decision via "
                            + "task_record_screening_decisions, "
                            + "and call task_verify_screening_ledger to guarantee 100% coverage with zero "
                            + "missing records.\n");
        }
        if (!sandboxActive && (offloadActive || readOnlyResume)) {
            sb.append("Read-only tools read_file / list_files / grep_files / glob_files ")
                    .append("are rooted directly at work/. ")
                    .append("Use \"screening_result.json\" instead of \"work/screening_result.json\".\n")
                    .append("Keep using \"work/<file>.json\" for SavePatrolReport and PublishStageResult.\n");
        }
        String wsRoot = sandboxActive ? workspaceRoot() : null;
        if (sandboxActive) {
            String prefix = "/".equals(wsRoot) ? "" : wsRoot;
            sb.append(
                    "An isolated Python/Shell execution sandbox is enabled for this subagent task at "
                            + wsRoot
                            + " (mounted exclusively to this task's directory: "
                            + prefix
                            + "/skills, "
                            + prefix
                            + "/work/tool_results, "
                            + prefix
                            + "/work/ledgers, "
                            + prefix
                            + "/output). You may use execute/read_file/write_file for SKILL scripts or Python "
                            + "data processing. Place ALL intermediate scripts, temporary data, and "
                            + "working files under "
                            + prefix
                            + "/work/. Do NOT write extra files into "
                            + prefix
                            + "/output/ unless the active SKILL or the user explicitly instructs you to "
                            + "export deliverable files there "
                            + "(the platform automatically archives the standard PDF report and process "
                            + "Markdown file).\n");
            sb.append("Never modify skills/. Use the official scripts directly. ")
                    .append("Do not write substitute validation scripts.\n");
            if (spec != null) {
                sb.append("After editing JSON, rerun the loaded SKILL's validators and wait for exit code 0 ")
                        .append("before PublishStageResult.\n");
            }
            sb.append("Run each official validator as a single direct execute command ")
                    .append("(python3 <script> <target_json>) without trailing \"; echo ...\", pipes \"|\" or \"||\". ")
                    .append("execute already returns Exit code.\n")
                    .append("Omit working_directory or use \".\" only. ")
                    .append("Never pass an absolute path like \"/workspace\".\n");
            sb.append("Official scripts:\n");
            SkillAssetIntegrityValidator.collectScriptFiles(definition.skills())
                    .forEach(path -> sb.append("- ").append(Path.of(wsRoot).resolve(path)).append('\n'));
        }
        sb.append("</runtime-context>\n\n");
        sb.append("<orchestrator-skill>\n");
        if (spec != null) {
            // 受控模式：仅注入平台通用的工作流阶段流转与产物发布管控指引（领域业务规则由各 SKILL 定义）
            sb.append("This published SKILL is the authoritative workflow. UpdateStage transitions are")
                    .append(" enforced. Publish every required stage result before moving on. Never return a")
                    .append(" final answer until all terminal exit requirements are met.\n")
                    .append("The session automatically entered the initial stage (").append(spec.initial())
                    .append("). Start work directly there on a new session. On resume, continue the current stage. ")
                    .append("After publishing the current result, use UpdateStage for an allowed next stage. ")
                    .append("Repeating UpdateStage for the current stage is idempotent. ")
                    .append("Check accepted on every UpdateStage and PublishStageResult. ")
                    .append("If false, stay in the current stage and fix the error.\n")
                    .append("A successful lookup with empty results is an evidence gap, not a tool")
                    .append(" failure. Record missing evidence in data_gaps and reserve tool_errors for")
                    .append(" operational failures. Never fabricate missing facts.\n\n");
            if (sandboxActive || offloadActive) {
                sb.append("After writing and validating work/<file>.json, reuse it in PublishStageResult ")
                        .append("with artifact_file_ref: \"work/<file>.json\". Write only a concise readable ")
                        .append("interpretation in content_markdown. Do not repeat the full JSON in ")
                        .append("content_markdown or data. Keep the file unchanged for later reads.\n");
            }
            if (properties.isStageContextEnabled()) {
                sb.append("History of earlier stages may be replaced by previous_stage_results in ")
                        .append("the successful UpdateStage receipt. Treat these as evidence only. ")
                        .append("Include key facts and file_ref paths in PublishStageResult.data. ")
                        .append("Use ReadStageResult with stage_result_id for missing details or truncated data. ")
                        .append("Never repeat a completed action to recover history.\n\n");
            }
            if (sandboxActive && properties.isStageBudgetEnabled()) {
                sb.append("For compacted write_file or execute inputs, use ReadStageInput with the original ")
                        .append("tool_call_id only when needed. Never replay commands or write placeholders.\n");
            }
        } else {
            // 自由模式：仅保留 skill 正文的业务指令/工具说明，无阶段流转与工具门控
            sb.append("This SKILL provides domain guidance and tool descriptions. ")
                    .append("Answer the user's question directly using available tools. ")
                    .append("No stage enforcement or workflow gating applies.\n\n");
        }
        sb.append(sandboxActive ? SandboxWorkspacePathResolver.renderSkillMarkdown(orchestrator.markdown(), wsRoot)
                : orchestrator.markdown()).append("\n</orchestrator-skill>\n");
        if (spec != null) {
            // 自由模式不拼 workflow-guard-manifest
            sb.append("<workflow-guard-manifest>\n")
                    .append(toJsonString(spec)).append("\n</workflow-guard-manifest>\n");
        }
        sb.append("<session-pinned-skills>\n")
                .append("Capability SKILLs are immutable for this session. Load one with ")
                .append("load_skill_through_path using its skill_id below and path SKILL.md.\n")
                .append(
                        toJsonString(
                                definition.skills().stream()
                                        .filter(skill -> SkillTypes.CAPABILITY.equals(skill.role()))
                                        .map(
                                                skill ->
                                                        Map.of(
                                                                "skill_id", skill.name(),
                                                                "description", skill.description(),
                                                                "version", skill.versionNo()))
                                        .toList()))
                .append("\n</session-pinned-skills>\n");
        return sb.toString();
    }

    /** 区分未到终态与终态尚缺证据，避免指示模型从终态继续推进。 */
    private String buildContinuationPrompt(WorkflowGuard guard, AgentState state) {
        String instruction = guard.isAtTerminalStage()
                ? "Already at the terminal stage. Stay here and complete every missing requirement "
                        + "before answering. Do not call UpdateStage."
                : "The workflow has not reached a terminal stage. Complete the current requirements "
                        + "and use UpdateStage to advance to an allowed next stage.";
        return "<workflow-guard-continuation>\n"
                + "The previous final response was rejected and was not delivered. " + instruction + "\n"
                + toJsonString(guard.completionError(state)) + "\n"
                + "</workflow-guard-continuation>";
    }

    /** 将必填的 JSON 节点反序列化为目标类型，为空时抛出运行时异常。 */
    private <T> T deserializeRequiredJson(JsonNode value, Class<T> type) {
        if (value == null || value.isNull()) {
            throw new IllegalStateException(ErrorMessages.WORKFLOW_CHECKPOINT_IS_UNAVAILABLE);
        }
        try {
            return objectMapper.treeToValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    ErrorMessages.WORKFLOW_CHECKPOINT_IS_INVALID, exception);
        }
    }

    /**
     * 仅供 workflowSpec / workflowState 使用：自由模式下这两列为 SQL NULL，正常返回 null。
     * 原 {@link #deserializeRequiredJson} 契约（null → 抛异常）保持不变。
     */
    private <T> T deserializeNullableJson(JsonNode value, Class<T> type) {
        if (value == null || value.isNull()) {
            return null;
        }
        return deserializeRequiredJson(value, type);
    }

    /** 将运行时对象序列化为 JSON 字符串。 */
    private String toJsonString(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_RUNTIME_VALUE, exception);
        }
    }

    /** 上游 LLM 网关自定义 Token 限流状态码（非标准，区别于标准 429 Too Many Requests）。 */
    private static final int UPSTREAM_TOKEN_RATE_LIMIT_STATUS = 430;

    /**
     * 判断异常是否为可重试的瞬时错误（上游网关断连、连接重置、超时、Token 限流等）。
     *
     * <p>注意：agentscope SDK 在流式传输错误路径上会丢弃 HttpTransportException 携带的状态码，
     * 仅保留拼接后的 message（形如 "HTTP transport error during streaming: HTTP request failed
     * with status 430 | Token rate limit reached | Response body: ..."），因此 {@link
     * OpenAIException#getStatusCode()} 在该场景下为 null。限流判定必须同时覆盖 status 字段与
     * message 文本两个来源；而"其余 4xx 不可重试"的保守判断只能在 status 已知时执行，否则无法
     * 区分限流与业务错误，一律视为瞬时错误交给有限重试兜底。
     */
    private boolean isTransientNetworkError(Throwable throwable) {
        Throwable cause = throwable;
        while (cause != null) {
            if (cause instanceof OpenAIException openAiEx) {
                Integer status = openAiEx.getStatusCode();
                if (status != null) {
                    if (status == 429 || status == UPSTREAM_TOKEN_RATE_LIMIT_STATUS) {
                        return true;
                    }
                    // 503：模型引擎过载（prefill backlog 达到上限），瞬时故障，可重试
                    if (status == 503) {
                        return true;
                    }
                    // 其余 4xx 业务错误（如鉴权失败、参数错误）不可重试
                    if (status >= 400 && status < 500) {
                        return false;
                    }
                } else if (isRateLimitedMessage(cause.getMessage())) {
                    // SDK 丢弃了 status，但 message 表明是限流：可重试
                    return true;
                }
            }
            if (cause instanceof IOException
                    || cause instanceof SocketTimeoutException
                    || cause instanceof ConnectException) {
                return true;
            }
            cause = cause.getCause() == null ? null : cause.getCause();
        }
        return false;
    }

    /** 判断异常消息是否表明上游返回了 Token 限流（标准 429 或网关自定义 430）。 */
    private boolean isRateLimitedMessage(String message) {
        if (message == null) {
            return false;
        }
        return message.contains("status 429")
                || message.contains("status " + UPSTREAM_TOKEN_RATE_LIMIT_STATUS)
                || message.toLowerCase().contains("rate limit");
    }

    /** TurnOutcome 类型：单轮流式执行结果，含输出文本、待人工交互项及是否被用户中断标记。 */
    private record TurnOutcome(String output, PendingInteraction pending, PendingAsyncJob asyncJob,
            boolean interrupted) {}
}
