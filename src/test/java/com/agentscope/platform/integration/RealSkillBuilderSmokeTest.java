package com.agentscope.platform.integration;


import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.service.SkillBuilderCommandService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "RUN_DEEPSEEK_INTEGRATION_TESTS", matches = "true")
@Transactional
class RealSkillBuilderSmokeTest {

    @Autowired private SkillBuilderCommandService commandService;

    @Test
    void shouldGenerateARealBuilderTurnAndRollbackAllRows() {
        var session =
                commandService.createSession(
                        new SkillBuilderCreateRequest("创建一个能力型 SKILL，用于把用户提供的会议记录整理为简洁的中文行动项列表。"));

        assertThat(session.messages())
                .extracting(message -> message.role())
                .containsExactly("user", "assistant");
        assertThat(session.draftMarkdown()).contains("---", "name:", "description:");
        assertThat(session.suggestedSkillType()).isIn("capability", "orchestrator");
        assertThat(session.readiness()).isBetween(0, 100);
    }
}
