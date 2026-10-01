package com.agentscope.platform.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.state.AgentState;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorkflowGuardTest {

    @Test
    void shouldRequireDeclaredExitConditionsAndAcceptShortMcpName() {
        WorkflowGuard guard = new WorkflowGuard(spec(), new WorkflowState());
        AgentState state = stateWithoutTools();

        assertThat(guard.transition("collect", state)).containsEntry("accepted", true);
        Map<String, Object> rejected = guard.transition("completed", state);

        assertThat(rejected).containsEntry("accepted", false);
        assertThat(guard.state().getCurrentStage()).isEqualTo("collect");

        AgentState completedState = stateWithTool("mcp__relations__search_customers");
        guard.recordHumanInteraction("review");
        guard.recordStageOutput("collect");

        assertThat(guard.transition("completed", completedState))
                .containsEntry("accepted", true);
        assertThat(guard.canFinish()).isTrue();
    }

    @Test
    void shouldNotAllowSkippingInitialStage() {
        WorkflowGuard guard = new WorkflowGuard(spec(), new WorkflowState());

        assertThat(guard.transition("completed", stateWithoutTools()))
                .containsEntry("accepted", false);
        assertThat(guard.state().getViolations())
                .extracting(value -> value.get("code"))
                .containsExactly("invalid_initial_stage");
    }

    private WorkflowManifestValidator.WorkflowSpec spec() {
        Map<String, WorkflowManifestValidator.WorkflowStage> stages = new LinkedHashMap<>();
        stages.put("collect", new WorkflowManifestValidator.WorkflowStage(
                List.of("completed"),
                false,
                new WorkflowManifestValidator.WorkflowExitRequirements(
                        List.of("search_customers"),
                        List.of("review"),
                        true)));
        stages.put("completed", new WorkflowManifestValidator.WorkflowStage(
                List.of(),
                true,
                new WorkflowManifestValidator.WorkflowExitRequirements(
                        List.of(), List.of(), false)));
        return new WorkflowManifestValidator.WorkflowSpec(1, "collect", Map.copyOf(stages));
    }

    private AgentState stateWithoutTools() {
        return AgentState.builder()
                .userId("platform")
                .sessionId("session")
                .build();
    }

    private AgentState stateWithTool(String name) {
        ToolResultBlock result = ToolResultBlock.builder()
                .id("call-1")
                .name(name)
                .output(TextBlock.builder().text("ok").build())
                .state(ToolResultState.SUCCESS)
                .build();
        Msg message = Msg.builder().role(MsgRole.TOOL).content(result).build();
        return AgentState.builder()
                .userId("platform")
                .sessionId("session")
                .addMessage(message)
                .build();
    }
}
