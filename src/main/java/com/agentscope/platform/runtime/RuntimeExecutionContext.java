package com.agentscope.platform.runtime;

import com.agentscope.platform.persistence.RuntimeJournalService;
import com.agentscope.platform.workflow.WorkflowGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.state.AgentState;

public record RuntimeExecutionContext(
        String sessionId,
        String runId,
        WorkflowGuard workflowGuard,
        RuntimeStateCodec stateCodec,
        RuntimeJournalService journalService,
        ObjectMapper objectMapper) {

    public void persistStageUpdate(AgentState state) {
        journalService.persistStageUpdate(
                sessionId,
                workflowGuard.state().getCurrentStage(),
                stateCodec.encode(state),
                objectMapper.valueToTree(workflowGuard.state()));
    }
}
