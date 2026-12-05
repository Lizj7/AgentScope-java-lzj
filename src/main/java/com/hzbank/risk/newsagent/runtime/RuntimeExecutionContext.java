package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.agentscope.core.state.AgentState;

/** RuntimeExecutionContext 类型，封装当前模块的数据与行为。 */
public record RuntimeExecutionContext(
        String sessionId,
        String runId,
        WorkflowGuard workflowGuard,
        RuntimeStateCodec stateCodec,
        RuntimeJournalService journalService,
        ObjectMapper objectMapper,
        JsonNode checkpointEnvelope) {

    /** 持久化运行过程数据，保证恢复所需记录完整。 */
    public void persistStageUpdate(AgentState state) {
        journalService.persistStageUpdate(
                sessionId,
                runId,
                workflowGuard.state().getCurrentStage(),
                stateCodec.encode(state, checkpointEnvelope),
                objectMapper.valueToTree(workflowGuard.state()));
    }
}
