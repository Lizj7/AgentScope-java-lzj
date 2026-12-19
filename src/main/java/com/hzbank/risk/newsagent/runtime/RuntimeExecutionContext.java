package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.state.AgentState;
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
        journalService.persistStageUpdate(
                sessionId,
                runId,
                workflowGuard.state().getCurrentStage(),
                stateCodec.encode(state, checkpointEnvelope),
                objectMapper.valueToTree(workflowGuard.state()));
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
