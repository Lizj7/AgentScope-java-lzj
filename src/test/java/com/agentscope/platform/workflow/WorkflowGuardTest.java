package com.agentscope.platform.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.state.AgentState;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

        assertThat(guard.transition("completed", completedState)).containsEntry("accepted", true);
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

    @Test
    void shouldEnforceBankScreeningBeforeLeavingScopeReviewInPublishedTemplate() throws Exception {
        String markdown =
                Files.readString(Path.of("docs/skills/hangzhou-bank-public-opinion-screening.md"));
        WorkflowGuard guard =
                new WorkflowGuard(
                        new WorkflowManifestValidator().parse(markdown), new WorkflowState());
        AgentState empty = stateWithoutTools();
        assertThat(guard.transition("event_intake", empty)).containsEntry("accepted", true);
        guard.recordStageOutput("event_intake");
        assertThat(guard.transition("scope_review", empty)).containsEntry("accepted", true);
        guard.recordHumanInteraction("customer_relation_confirmation");
        guard.recordStageOutput("scope_review");

        assertThat(guard.transition("risk_analysis", empty)).containsEntry("accepted", false);
        AgentState screened = stateWithTool("mcp__risk_exposures__screen_bank_credit_customers");
        assertThat(guard.transition("risk_analysis", screened)).containsEntry("accepted", true);
        guard.recordStageOutput("risk_analysis");
        assertThat(guard.transition("report", screened)).containsEntry("accepted", false);
        AgentState screenedAgain =
                AgentState.builder()
                        .userId("platform")
                        .sessionId("session")
                        .addMessage(screened.getContext().get(0))
                        .addMessage(
                                stateWithTool("mcp__risk_exposures__screen_bank_credit_customers")
                                        .getContext()
                                        .get(0))
                        .build();
        assertThat(guard.transition("report", screenedAgain)).containsEntry("accepted", true);
    }

    private WorkflowManifestValidator.WorkflowSpec spec() {
        Map<String, WorkflowManifestValidator.WorkflowStage> stages = new LinkedHashMap<>();
        stages.put(
                "collect",
                new WorkflowManifestValidator.WorkflowStage(
                        List.of("completed"),
                        false,
                        new WorkflowManifestValidator.WorkflowExitRequirements(
                                List.of("search_customers"), List.of("review"), true)));
        stages.put(
                "completed",
                new WorkflowManifestValidator.WorkflowStage(
                        List.of(),
                        true,
                        new WorkflowManifestValidator.WorkflowExitRequirements(
                                List.of(), List.of(), false)));
        return new WorkflowManifestValidator.WorkflowSpec(1, "collect", Map.copyOf(stages));
    }

    private AgentState stateWithoutTools() {
        return AgentState.builder().userId("platform").sessionId("session").build();
    }

    private AgentState stateWithTool(String name) {
        ToolResultBlock result =
                ToolResultBlock.builder()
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
