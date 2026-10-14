package com.agentscope.platform.skillbuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

class SkillMarkdownSupportTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldCanonicalizeReservedFrontmatterWithoutDroppingWorkflow() {
        String result =
                SkillMarkdownSupport.canonicalMarkdown(
                        "review-skill",
                        "Review \"content\"",
                        """
                        ---
                        name: old
                        description: old description
                        workflow:
                          version: 1
                        ---
                        # Instructions
                        """,
                        objectMapper);

        assertThat(result)
                .startsWith(
                        """
                        ---
                        name: review-skill
                        description: "Review \\"content\\""
                        workflow:
                          version: 1
                        ---

                        # Instructions
                        """);
    }

    @Test
    void shouldPreserveNestedMetadataAndReplaceMultilineDescription() {
        String result =
                SkillMarkdownSupport.canonicalMarkdown(
                        "test-skill",
                        "line one\nline two",
                        """
                        ---
                        name: old-name
                        description: |
                          previous multiline
                          description
                        config:
                          name: retained
                        ---
                        # Test
                        """,
                        objectMapper);
        assertThat(result).contains("name: retained").doesNotContain("previous multiline");
        var parsed = SkillArchiveCodec.read(SkillArchiveCodec.write(result, java.util.List.of()));
        assertThat(parsed.description()).isEqualTo("line one\nline two");
    }

    @Test
    void shouldAcceptOnlySafeUtf8TextResourcePaths() {
        assertThat(SkillMarkdownSupport.validateResourcePath("reference", " references\\rules.md "))
                .isEqualTo("references/rules.md");

        assertThatThrownBy(
                        () ->
                                SkillMarkdownSupport.validateResourcePath(
                                        "reference", "references/../secret.md"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () ->
                                SkillMarkdownSupport.validateResourcePath(
                                        "script", "/scripts/run.sh"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> SkillMarkdownSupport.validateResourcePath("asset", "assets/logo.png"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
