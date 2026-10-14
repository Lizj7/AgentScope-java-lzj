package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.tool.ToolCallParam;

import org.junit.jupiter.api.Test;

import java.util.Map;

class LoadPinnedSkillToolTest {

    private final SessionPinnedSkillRepository repository =
            mock(SessionPinnedSkillRepository.class);

    private final LoadPinnedSkillTool tool = new LoadPinnedSkillTool(repository);

    private final RuntimeContext runtimeContext =
            RuntimeContext.builder().userId("platform").sessionId("session-1").build();

    @Test
    void shouldLoadPinnedSkillByStableName() {
        AgentSkill skill =
                new AgentSkill(
                        "event-understanding",
                        "Understand events",
                        "# Event instructions",
                        Map.of("references/checklist.md", "# Checklist"),
                        "database:version-1");
        when(repository.getAllSkills(runtimeContext)).thenReturn(java.util.List.of(skill));

        ToolResultBlock result =
                tool.callAsync(
                                parameter(
                                        Map.of(
                                                "skillId", "event-understanding",
                                                "path", "SKILL.md")))
                        .block();

        assertThat(result.getState()).isEqualTo(ToolResultState.SUCCESS);
        assertThat(((TextBlock) result.getOutput().get(0)).getText())
                .contains("Loaded immutable session SKILL: event-understanding")
                .contains("# Event instructions");
    }

    @Test
    void shouldLoadResourceBySdkSkillId() {
        AgentSkill skill =
                new AgentSkill(
                        "event-understanding",
                        "Understand events",
                        "# Event instructions",
                        Map.of("references/checklist.md", "# Checklist"),
                        "database:version-1");
        when(repository.getAllSkills(runtimeContext)).thenReturn(java.util.List.of(skill));

        ToolResultBlock result =
                tool.callAsync(
                                parameter(
                                        Map.of(
                                                "skillId",
                                                skill.getSkillId(),
                                                "path",
                                                "references/checklist.md")))
                        .block();

        assertThat(result.getState()).isEqualTo(ToolResultState.SUCCESS);
        assertThat(((TextBlock) result.getOutput().get(0)).getText()).contains("# Checklist");
    }

    @Test
    void shouldRejectPathTraversal() {
        ToolResultBlock result =
                tool.callAsync(
                                parameter(
                                        Map.of(
                                                "skillId", "event-understanding",
                                                "path", "../secret.txt")))
                        .block();

        assertThat(result.getState()).isEqualTo(ToolResultState.ERROR);
        assertThat(((TextBlock) result.getOutput().get(0)).getText()).contains("超出");
    }

    private ToolCallParam parameter(Map<String, Object> input) {
        ToolUseBlock block =
                ToolUseBlock.builder()
                        .id("call-1")
                        .name(LoadPinnedSkillTool.TOOL_NAME)
                        .input(input)
                        .build();
        return ToolCallParam.builder()
                .toolUseBlock(block)
                .input(input)
                .runtimeContext(runtimeContext)
                .build();
    }
}
