package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolResultMessageBuilder;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 运行期间共享的工作流检查点与审计服务。 */
@Slf4j
public record RuntimeExecutionContext(
        String sessionId,
        String runId,
        WorkflowGuard workflowGuard,
        RuntimeStateCodec stateCodec,
        RuntimeJournalService journalService,
        ObjectMapper objectMapper,
        JsonNode checkpointEnvelope,
        Path taskWorkDir,
        String sandboxWorkspaceRoot,
        Map<String, List<String>> officialValidationScriptsBySkill) {

    /** 兼容没有任务工作目录的旧运行上下文。 */
    public RuntimeExecutionContext(String sessionId, String runId, WorkflowGuard workflowGuard,
            RuntimeStateCodec stateCodec, RuntimeJournalService journalService, ObjectMapper objectMapper,
            JsonNode checkpointEnvelope) {
        this(sessionId, runId, workflowGuard, stateCodec, journalService, objectMapper, checkpointEnvelope,
                null, null, Map.of());
    }

    /** 【响应式阶段工具回调】持久化阶段和 SDK 状态，保证检查点可恢复。 */
    public void persistStageUpdate(AgentState state) {
        persistStageUpdate(state, null, null);
    }

    /** 【响应式阶段工具回调】持久化阶段和包含本次工具回执的独立 SDK 状态快照。 */
    public void persistStageUpdate(AgentState state, ToolUseBlock call, ToolResultBlock receipt) {
        journalService.persistStageUpdate(
                sessionId,
                runId,
                workflowGuard.state().getCurrentStage(),
                encodeStateWithToolResult(state, call, receipt),
                objectMapper.valueToTree(workflowGuard.state()));
    }

    /** 克隆状态并补齐当前工具回执，避免落库检查点残留 pending tool call 且不污染运行中 state。 */
    JsonNode encodeStateWithToolResult(AgentState state, ToolUseBlock call, ToolResultBlock receipt) {
        if (call == null || receipt == null) {
            return stateCodec.encode(state, checkpointEnvelope);
        }
        AgentState snapshot = AgentState.fromJsonString(state.toJson());
        List<Msg> context = snapshot.contextMutable();
        String callId = call.getId();
        boolean alreadyPresent = context.stream()
                .flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .anyMatch(block -> callId != null && callId.equals(block.getId()));
        if (!alreadyPresent) {
            int assistantIndex = -1;
            String assistantName = "platform";
            for (int i = context.size() - 1; i >= 0; i--) {
                Msg message = context.get(i);
                if (message.getRole() == MsgRole.ASSISTANT
                        && message.getContentBlocks(ToolUseBlock.class).stream()
                                .anyMatch(block -> callId != null && callId.equals(block.getId()))) {
                    assistantIndex = i;
                    if (message.getName() != null && !message.getName().isBlank()) {
                        assistantName = message.getName();
                    }
                    break;
                }
            }
            Msg toolMsg = ToolResultMessageBuilder.buildToolResultMsg(receipt, call, assistantName);
            if (assistantIndex >= 0) {
                int insertAt = assistantIndex + 1;
                while (insertAt < context.size() && context.get(insertAt).getRole() == MsgRole.TOOL) {
                    insertAt++;
                }
                context.add(insertAt, toolMsg);
            } else {
                context.add(toolMsg);
            }
        }
        return stateCodec.encode(snapshot, checkpointEnvelope);
    }

    /** 【工具回调或门禁异步调度】审计异常不影响原工具的拒绝结果。 */
    public void recordGateRejectedEvent(Map<String, Object> payload) {
        if (journalService == null) {
            return;
        }
        try {
            journalService.persistEvents(sessionId, runId,
                    List.of(new PlatformEvent("WORKFLOW_GATE_REJECTED", payload)));
        } catch (RuntimeException exception) {
            log.warn("Failed to record workflow rejection for session {} run {} ({})",
                    sessionId, runId, exception.getClass().getSimpleName());
        }
    }

    /** 【响应式工具回调】统一阶段工具的业务状态与回执，并为拒绝事件展开错误字段。 */
    ToolResultBlock gateResult(String id, String name, Map<String, Object> response) {
        boolean accepted = Boolean.TRUE.equals(response.get("accepted"));
        if (!accepted && response.get("error") instanceof Map<?, ?> error) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("tool_name", name);
            error.forEach((key, value) -> payload.put(key.toString(), value));
            recordGateRejectedEvent(payload);
        }
        try {
            return ToolResultBlock.text(objectMapper.writeValueAsString(response))
                    .withIdAndName(id, name)
                    .withState(accepted ? ToolResultState.SUCCESS : ToolResultState.ERROR);
        } catch (JsonProcessingException exception) {
            return ToolResultBlock.error(ErrorMessages.WORKFLOW_TRANSITION_SERIALIZATION_FAILED)
                    .withIdAndName(id, name);
        }
    }
}
