package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.config.OpenAIModelFactory;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.runtime.McpClientFactory.ConnectedMcps;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.PendingInteraction;
import com.agentscope.platform.runtime.RuntimeModels.PlatformEvent;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.agentscope.platform.service.RuntimeJournalService;
import com.agentscope.platform.workflow.WorkflowGuard;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.agentscope.platform.workflow.WorkflowState;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.RequireExternalExecutionEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ToolCallDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultDataDeltaEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.harness.agent.HarnessAgent;

import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** AgentScopeRuntime 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class AgentScopeRuntime {

    private static final int MAX_GUARD_CONTINUATIONS = 2;

    private final PlatformProperties properties;

    private final RuntimeConfigurationRepository configurationRepository;

    private final SkillPackageMaterializer skillMaterializer;

    private final SessionPinnedSkillRepository skillRepository;

    private final McpClientFactory mcpClientFactory;

    private final RuntimeStateCodec stateCodec;

    private final RuntimeJournalService journalService;

    private final HumanInteractionContractService humanInteractionContracts;

    private final ObjectMapper objectMapper;

    /** 处理 execute 对应的业务逻辑。 */
    public RuntimeResult execute(RuntimeCheckpoint checkpoint) {
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED);
        }
        AgentDefinition definition =
                configurationRepository.findPinnedAgent(
                        checkpoint.agentId(), checkpoint.bindingSnapshot());
        skillMaterializer.materializeRun(
                checkpoint.sessionId(), checkpoint.runId(), definition.skills());
        WorkflowManifestValidator.WorkflowSpec workflowSpec =
                treeValue(checkpoint.workflowSpec(), WorkflowManifestValidator.WorkflowSpec.class);
        WorkflowState workflowState = treeValue(checkpoint.workflowState(), WorkflowState.class);
        WorkflowGuard guard = new WorkflowGuard(workflowSpec, workflowState);
        AgentState agentState = stateCodec.decode(checkpoint.agentState(), checkpoint.sessionId());
        if (agentState == null) {
            agentState =
                    AgentState.builder()
                            .userId("platform")
                            .sessionId(checkpoint.sessionId())
                            .build();
        }
        RuntimeContext runtimeContext =
                RuntimeContext.builder()
                        .userId("platform")
                        .sessionId(checkpoint.sessionId())
                        .agentState(agentState)
                        .put(
                                RuntimeExecutionContext.class,
                                new RuntimeExecutionContext(
                                        checkpoint.sessionId(),
                                        checkpoint.runId(),
                                        guard,
                                        stateCodec,
                                        journalService,
                                        objectMapper,
                                        checkpoint.agentState()))
                        .build();
        Toolkit toolkit = toolkit();
        try (ConnectedMcps ignored = mcpClientFactory.connect(definition.mcps(), toolkit);
                HarnessAgent agent = buildAgent(definition, workflowSpec, toolkit)) {
            List<PlatformEvent> events = new ArrayList<>();
            TurnOutcome outcome =
                    stream(agent, initialMessages(checkpoint), runtimeContext, events);
            int continuation = 0;
            while (outcome.pending() == null
                    && !guard.canFinish()
                    && continuation < MAX_GUARD_CONTINUATIONS) {
                continuation++;
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("attempt", continuation);
                payload.put("error", guard.completionError());
                events.add(new PlatformEvent("WORKFLOW_GUARD_CONTINUATION", payload));
                outcome =
                        stream(
                                agent,
                                List.of(
                                        Msg.builder()
                                                .role(MsgRole.USER)
                                                .name("workflow_guard")
                                                .textContent(
                                                        continuationPrompt(
                                                                guard,
                                                                runtimeContext.getAgentState()))
                                                .build()),
                                runtimeContext,
                                events);
            }
            AgentState finalState = runtimeContext.getAgentState();
            if (outcome.pending() != null) {
                return new RuntimeResult(
                        RecordStatus.WAITING_HUMAN,
                        null,
                        stateCodec.encode(finalState, checkpoint.agentState()),
                        objectMapper.valueToTree(guard.state()),
                        guard.state().getCurrentStage(),
                        outcome.pending(),
                        null,
                        List.copyOf(events));
            }
            if (!guard.canFinish()) {
                Map<String, Object> error = new LinkedHashMap<>(guard.completionError());
                error.put("continuation_attempts", continuation);
                error.put("unmet_requirements", guard.unmetCurrentRequirements(finalState));
                return new RuntimeResult(
                        RecordStatus.FAILED,
                        null,
                        stateCodec.encode(finalState, checkpoint.agentState()),
                        objectMapper.valueToTree(guard.state()),
                        guard.state().getCurrentStage(),
                        null,
                        json(error),
                        List.copyOf(events));
            }
            return new RuntimeResult(
                    RecordStatus.SUCCEEDED,
                    outcome.output(),
                    stateCodec.encode(finalState, checkpoint.agentState()),
                    objectMapper.valueToTree(guard.state()),
                    guard.state().getCurrentStage(),
                    null,
                    null,
                    List.copyOf(events));
        }
    }

    /** 处理 executeDebug 对应的业务逻辑。 */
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
        try (ConnectedMcps ignored = mcpClientFactory.connect(definition.mcps(), toolkit);
                HarnessAgent agent = buildDebugAgent(definition, toolkit)) {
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

    /** 处理 toolkit 对应的业务逻辑。 */
    private Toolkit toolkit() {
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new UpdateStageTool());
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new RequestHumanInputTool());
        toolkit.registerAgentTool(new LoadPinnedSkillTool(skillRepository));
        return toolkit;
    }

    /** 处理 buildAgent 对应的业务逻辑。 */
    private HarnessAgent buildAgent(
            AgentDefinition definition,
            WorkflowManifestValidator.WorkflowSpec spec,
            Toolkit toolkit) {
        Set<String> allowedTools = new LinkedHashSet<>(toolkit.getToolNames());
        HarnessAgent agent =
                HarnessAgent.builder()
                        .agentId(definition.id())
                        .name(definition.name())
                        .sysPrompt(systemPrompt(definition, spec))
                        .model(model(definition))
                        .toolkit(toolkit)
                        .maxIters(definition.maxIterations())
                        .enablePendingToolRecovery(false)
                        .disableFilesystemTools()
                        .disableShellTool()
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
                        .disableToolResultEviction()
                        .build();
        removeUnapprovedHarnessTools(agent, allowedTools);
        return agent;
    }

    /** 处理 buildDebugAgent 对应的业务逻辑。 */
    private HarnessAgent buildDebugAgent(AgentDefinition definition, Toolkit toolkit) {
        Set<String> allowedTools = new LinkedHashSet<>(toolkit.getToolNames());
        HarnessAgent agent =
                HarnessAgent.builder()
                        .agentId(definition.id() + "-debug")
                        .name(definition.name())
                        .sysPrompt(
                                definition.systemPrompt()
                                        + "\n"
                                        + "This is a debug run. Use GetRuntimeInfo when runtime"
                                        + " metadata is needed.")
                        .model(model(definition))
                        .toolkit(toolkit)
                        .maxIters(definition.maxIterations())
                        .enablePendingToolRecovery(false)
                        .disableFilesystemTools()
                        .disableShellTool()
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
                        .disableToolResultEviction()
                        .build();
        removeUnapprovedHarnessTools(agent, allowedTools);
        return agent;
    }

    /** 处理 removeUnapprovedHarnessTools 对应的业务逻辑。 */
    private void removeUnapprovedHarnessTools(HarnessAgent agent, Set<String> allowedTools) {
        List<String> unapproved =
                agent.getToolkit().getToolNames().stream()
                        .filter(name -> !allowedTools.contains(name))
                        .toList();
        unapproved.forEach(agent.getToolkit()::removeTool);
    }

    /** 处理 model 对应的业务逻辑。 */
    private OpenAIChatModel model(AgentDefinition definition) {
        return OpenAIModelFactory.create(
                properties, definition.modelName(), definition.temperature(), true);
    }

    /** 处理 initialMessages 对应的业务逻辑。 */
    private List<Msg> initialMessages(RuntimeCheckpoint checkpoint) {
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

    /** 处理 stream 对应的业务逻辑。 */
    private TurnOutcome stream(
            HarnessAgent agent,
            List<Msg> messages,
            RuntimeContext context,
            List<PlatformEvent> events) {
        RuntimeExecutionContext execution = context.get(RuntimeExecutionContext.class);
        List<AgentEvent> sdkEvents =
                journalEvents(
                                agent.streamEvents(messages, context),
                                execution.sessionId(),
                                execution.runId())
                        .collectList()
                        .block();
        String output = null;
        PendingInteraction pending = null;
        for (AgentEvent event : sdkEvents == null ? List.<AgentEvent>of() : sdkEvents) {
            if (event instanceof AgentResultEvent resultEvent) {
                output = resultEvent.getResult().getTextContent();
            } else if (event instanceof RequireExternalExecutionEvent requireEvent
                    && !requireEvent.getToolCalls().isEmpty()) {
                ToolUseBlock call = requireEvent.getToolCalls().get(0);
                pending =
                        new PendingInteraction(
                                requireEvent.getReplyId(),
                                call.getId(),
                                call.getName(),
                                humanInteractionContracts.normalizeForPersistence(
                                        new LinkedHashMap<>(call.getInput())));
            }
        }
        return new TurnOutcome(output, pending);
    }

    /** 处理 journalEvents 对应的业务逻辑。 */
    Flux<AgentEvent> journalEvents(Flux<AgentEvent> source, String sessionId, String runId) {
        return source.bufferTimeout(
                        RuntimeLimits.DEFAULT_MODEL_ITERATIONS,
                        Duration.ofMillis(RuntimeLimits.MODEL_TIMEOUT_SECONDS))
                .doOnNext(
                        batch -> {
                            List<PlatformEvent> updates = new ArrayList<>();
                            for (AgentEvent event : batch) {
                                // Keep tool details for expandable execution records; private
                                // reasoning is excluded.
                                if (event instanceof TextBlockDeltaEvent
                                        || event instanceof ToolCallStartEvent
                                        || event instanceof ToolCallDeltaEvent
                                        || event instanceof ToolResultTextDeltaEvent
                                        || event instanceof ToolResultDataDeltaEvent
                                        || event instanceof ToolResultEndEvent
                                        || event.getType().name().equals("MODEL_CALL_START")
                                        || event instanceof AgentResultEvent
                                        || event instanceof RequireExternalExecutionEvent) {
                                    PlatformEvent update = normalize(event);
                                    if (event instanceof TextBlockDeltaEvent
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

    /** 归一化输入数据，保持接口与内部模型一致。 */
    private PlatformEvent normalize(AgentEvent event) {
        String type = event.getType().name();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sdk_event_type", event.getType().name());
        payload.put("event_id", event.getId());
        payload.put("source", event.getSource());
        if (event instanceof TextBlockDeltaEvent delta) {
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

    /** 处理 systemPrompt 对应的业务逻辑。 */
    private String systemPrompt(
            AgentDefinition definition, WorkflowManifestValidator.WorkflowSpec spec) {
        SkillPackage orchestrator =
                definition.skills().stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .findFirst()
                        .orElseThrow();
        return definition.systemPrompt()
                + "\n\n"
                + "<orchestrator-skill>\n"
                + "This published SKILL is the authoritative workflow. UpdateStage transitions are"
                + " enforced. Publish every required stage result before moving on. Never return a"
                + " final answer before a terminal stage.\n"
                + "A successful lookup with query_status=no_match is an evidence gap, not a tool"
                + " failure. Put empty lookup outcomes in data_gaps; reserve tool_errors for"
                + " operational failures. Never infer no risk from missing data. For bank"
                + " public-opinion screening, the event entity is the analysis subject and the bank"
                + " is the exposure owner. Retain intermediary entities in transmission paths. Use"
                + " screen_bank_credit_customers when available to intersect event-related entity"
                + " codes with bank customer identities and credit facility snapshots at the"
                + " specified date. Include undrawn and off-balance exposures; do not require an"
                + " ownership path to the bank.\n\n"
                + orchestrator.markdown()
                + "\n</orchestrator-skill>\n<workflow-guard-manifest>\n"
                + json(spec)
                + "\n</workflow-guard-manifest>\n<session-pinned-skills>\n"
                + "Capability SKILLs are immutable for this session. Load one with "
                + "load_skill_through_path using its skill_id below and path SKILL.md.\n"
                + json(
                        definition.skills().stream()
                                .filter(skill -> SkillTypes.CAPABILITY.equals(skill.role()))
                                .map(
                                        skill ->
                                                Map.of(
                                                        "skill_id", skill.name(),
                                                        "description", skill.description(),
                                                        "version", skill.versionNo()))
                                .toList())
                + "\n</session-pinned-skills>";
    }

    /** 处理 continuationPrompt 对应的业务逻辑。 */
    private String continuationPrompt(WorkflowGuard guard, AgentState state) {
        Map<String, Object> missing = guard.unmetCurrentRequirements(state);
        return "<workflow-guard-continuation>\n"
                + "The previous final response was rejected and was not delivered because the "
                + "workflow has not reached a terminal stage. Continue the orchestrator workflow.\n"
                + "Current stage: "
                + String.valueOf(guard.state().getCurrentStage())
                + "\n"
                + "Allowed next stages: "
                + json(guard.allowedNext())
                + "\n"
                + "Unmet requirements: "
                + json(missing)
                + "\n"
                + "Use the available tools; final text is allowed only at a terminal stage.\n"
                + "</workflow-guard-continuation>";
    }

    /** 处理 treeValue 对应的业务逻辑。 */
    private <T> T treeValue(JsonNode value, Class<T> type) {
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

    /** 处理 json 对应的业务逻辑。 */
    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_RUNTIME_VALUE, exception);
        }
    }

    /** TurnOutcome 类型，封装当前模块的数据与行为。 */
    private record TurnOutcome(String output, PendingInteraction pending) {}
}
