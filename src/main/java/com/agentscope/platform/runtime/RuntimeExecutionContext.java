package com.agentscope.platform.runtime;

import com.agentscope.platform.persistence.RuntimeJournalService;
import com.agentscope.platform.workflow.WorkflowGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import io.agentscope.core.state.AgentState;

public record RuntimeExecutionContext(
        String sessionId,
        String runId,
        WorkflowGuard workflowGuard,
        RuntimeStateCodec stateCodec,
        RuntimeJournalService journalService,
        ObjectMapper objectMapper,
        JsonNode checkpointEnvelope) {

    public void persistStageUpdate(AgentState state) {
        journalService.persistStageUpdate(
                sessionId,
                runId,
                workflowGuard.state().getCurrentStage(),
                stateCodec.encode(state, checkpointEnvelope),
                objectMapper.valueToTree(workflowGuard.state()));
    }
}
