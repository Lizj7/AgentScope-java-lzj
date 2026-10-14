package com.agentscope.platform.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.common.exception.WorkflowDefinitionException;

import org.junit.jupiter.api.Test;

class WorkflowManifestValidatorTest {

    private final WorkflowManifestValidator validator = new WorkflowManifestValidator();

    @Test
    void shouldParseAValidWorkflowManifest() {
        WorkflowManifestValidator.WorkflowSpec spec =
                validator.parse(
                        """
                        ---
                        workflow:
                          version: 1
                          initial: collect
                          stages:
                            collect:
                              next: [report]
                              exit_requires:
                                tools: [search_customers]
                                human_interactions: [confirm_scope]
                                stage_output: true
                            report:
                              terminal: true
                        ---
                        # Investigation workflow
                        """);

        assertThat(spec.initial()).isEqualTo("collect");
        assertThat(spec.stages()).containsOnlyKeys("collect", "report");
        assertThat(spec.stages().get("collect").exitRequires().tools())
                .containsExactly("search_customers");
    }

    @Test
    void shouldRequireFrontmatterForPublishedOrchestrators() {
        assertThatThrownBy(
                        () ->
                                validator.validateForPublication(
                                        "# no manifest", "orchestrator", true))
                .isInstanceOf(WorkflowDefinitionException.class)
                .hasMessageContaining("前置元数据");
    }

    @Test
    void shouldIgnoreWorkflowForDraftsAndCapabilities() {
        validator.validateForPublication("# draft", "orchestrator", false);
        validator.validateForPublication("# capability", "capability", true);
    }

    @Test
    void shouldRejectUnknownFieldsAndUnreachableStages() {
        assertThatThrownBy(
                        () ->
                                validator.parse(
                                        """
                                        ---
                                        workflow:
                                          initial: start
                                          typo: rejected
                                          stages:
                                            start:
                                              terminal: true
                                        ---
                                        """))
                .isInstanceOf(WorkflowDefinitionException.class)
                .hasMessageContaining("未知字段");

        assertThatThrownBy(
                        () ->
                                validator.parse(
                                        """
                                        ---
                                        workflow:
                                          initial: start
                                          stages:
                                            start:
                                              terminal: true
                                            orphan:
                                              terminal: true
                                        ---
                                        """))
                .isInstanceOf(WorkflowDefinitionException.class)
                .hasMessageContaining("无法到达的阶段");
    }

    @Test
    void shouldRejectInvalidTransitionsAndDuplicateRequirements() {
        assertThatThrownBy(
                        () ->
                                validator.parse(
                                        """
                                        ---
                                        workflow:
                                          initial: start
                                          stages:
                                            start:
                                              next: []
                                            done:
                                              terminal: true
                                        ---
                                        """))
                .isInstanceOf(WorkflowDefinitionException.class)
                .hasMessageContaining("必须定义后续阶段");

        assertThatThrownBy(
                        () ->
                                validator.parse(
                                        """
                                        ---
                                        workflow:
                                          initial: start
                                          stages:
                                            start:
                                              next: [done]
                                              exit_requires:
                                                tools: [search, search]
                                            done:
                                              terminal: true
                                        ---
                                        """))
                .isInstanceOf(WorkflowDefinitionException.class)
                .hasMessageContaining("不能重复");
    }
}
