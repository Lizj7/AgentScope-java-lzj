package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** 验证主智能体系统提示词优先从数据库加载、自动剥离 YAML frontmatter、异常时安全回退兜底模板并注入动态区块。 */
class SupervisorPromptServiceTest {

    @Test
    void loadsPublishedDbPromptStrippingFrontmatterAndAppendsDynamicSections() {
        SupervisorProperties props = new SupervisorProperties();
        PmgSkillVersionMapper versionMapper = Mockito.mock(PmgSkillVersionMapper.class);
        when(versionMapper.findLatestPublishedMarkdownBySkillName("supervisor-system-prompt"))
                .thenReturn("---\nname: supervisor-system-prompt\ndescription: 主提示词\n---\n你是自定义数据库主智能体提示词。");

        SupervisorPromptService promptService = new SupervisorPromptService(props, versionMapper);
        String loaded = promptService.loadBaseSystemPrompt();
        assertFalse(loaded.contains("name: supervisor-system-prompt"));
        assertTrue(loaded.contains("你是自定义数据库主智能体提示词。"));

        PmgAgentMapper agentMapper = Mockito.mock(PmgAgentMapper.class);
        SupervisorTaskRepository taskRepo = Mockito.mock(SupervisorTaskRepository.class);
        ChatRepository chatRepo = Mockito.mock(ChatRepository.class);
        when(taskRepo.listSessionsByConversation("conv-1")).thenReturn(List.of());

        PmgAgentEntity pyAgent = new PmgAgentEntity();
        pyAgent.setId("agent-py-1");
        pyAgent.setName("python-sandbox-runner");
        pyAgent.setDescription("在隔离 OpenSandbox 容器中执行 Python 脚本并返回输出与产物文件");

        SupervisorContextAssembler assembler =
                new SupervisorContextAssembler(props, promptService, agentMapper, taskRepo, chatRepo);
        String fullPrompt = assembler.buildSystemPrompt("conv-1", List.of(pyAgent));
        assertTrue(fullPrompt.contains("你是自定义数据库主智能体提示词。"));
        assertTrue(fullPrompt.contains("python-sandbox-runner"));
        assertTrue(fullPrompt.contains("agent-py-1"));
        assertTrue(fullPrompt.contains("当前对话实时子任务看板"));
    }

    @Test
    void fallsBackToClasspathTemplateWhenDbPromptMissingOrErrors() {
        SupervisorProperties props = new SupervisorProperties();
        PmgSkillVersionMapper versionMapper = Mockito.mock(PmgSkillVersionMapper.class);
        when(versionMapper.findLatestPublishedMarkdownBySkillName("supervisor-system-prompt"))
                .thenReturn(null);

        SupervisorPromptService promptService = new SupervisorPromptService(props, versionMapper);
        String fallback = promptService.loadBaseSystemPrompt();
        assertTrue(fallback.contains("Super-Agent"));
        assertTrue(fallback.contains("python-sandbox-runner"));

        when(versionMapper.findLatestPublishedMarkdownBySkillName("supervisor-system-prompt"))
                .thenThrow(new RuntimeException("db timeout"));
        String fallbackOnErr = promptService.loadBaseSystemPrompt();
        assertTrue(fallbackOnErr.contains("Super-Agent"));
    }
}
