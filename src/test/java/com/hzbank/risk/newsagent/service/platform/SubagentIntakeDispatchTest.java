package com.hzbank.risk.newsagent.service.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.config.platform.WorkflowIntakeGateProperties;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository.AgentOrchestratorProfile;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.runtime.supervisor.DispatchSubagentTool;
import com.hzbank.risk.newsagent.runtime.supervisor.SupervisorExecutionContext;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceEditFileTool;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceWriteFileTool;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.tool.ToolCallParam;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SubagentIntakeDispatchTest {
    private final ChatModel model = mock(ChatModel.class);
    private final SupervisorTaskRepository tasks = mock(SupervisorTaskRepository.class);
    private final SessionCommandRepository sessions = mock(SessionCommandRepository.class);
    private final RuntimeConfigurationRepository config = mock(RuntimeConfigurationRepository.class);
    private final SessionExecutionCoordinator runner = mock(SessionExecutionCoordinator.class);
    private final OpenSandboxLifecycleManager sandbox = mock(OpenSandboxLifecycleManager.class);
    private final ModelCatalogService catalog = mock(ModelCatalogService.class);
    private final SupervisorWorkspaceService workspace = mock(SupervisorWorkspaceService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final WorkflowIntakeGateService gate = new WorkflowIntakeGateService(
            new WorkflowIntakeGateProperties(), new PlatformProperties(), config, model, mapper);
    private final List<String> events = new ArrayList<>();
    private SupervisorExecutionContext context;
    private SubagentTaskDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = spy(new SubagentTaskDispatcher(new SupervisorProperties(), tasks, config, sessions, runner,
                null, mock(CutoverService.class), catalog, new WorkflowManifestValidator(),
                mock(RuntimeStateCodec.class),
                null, null, sandbox, new TransactionTemplate(mock(PlatformTransactionManager.class)), null));
        doReturn(0).when(dispatcher).tryDispatchPending();
        var agent = new PmgAgentEntity();
        agent.setId("allowed");
        agent.setName("助手");
        var second = new PmgAgentEntity();
        second.setId("other");
        context = new SupervisorExecutionContext("conv", "message", "req", "op", "node", "model",
                List.of(agent, second), dispatcher, tasks, null, workspace, null, null, null, mapper,
                (name, data) -> events.add(name));
        when(config.findOrchestratorProfile("allowed")).thenReturn(Optional.of(
                new AgentOrchestratorProfile("allowed", "助手", "公开简介", "private", "internal", "secret")));
    }

    @AfterEach
    void close() {
        gate.shutdown();
    }

    @Test
    void rejectedOriginalCannotBeRewrittenOrRetriedWithAnotherTargetOrArtifact() {
        var turn = gate.startTurn("聊聊你的特长", false, "conv", false);
        var tool = new DispatchSubagentTool(context, turn);
        when(model.generate(anyString(), anyList())).thenReturn("{\"accepted\":false,\"capability\":true}");
        for (String target : List.of("allowed", "other")) {
            var result = tool.callAsync(call(target, List.of("ref"))).block();
            assertEquals(ToolResultState.SUCCESS, result.getState());
        }
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Msg>> messages = ArgumentCaptor.forClass(List.class);
        verify(model).generate(anyString(), messages.capture());
        String prompt = messages.getValue().get(0).getTextContent();
        assertTrue(prompt.contains("聊聊你的特长"));
        assertTrue(prompt.contains("公开简介"));
        assertFalse(prompt.contains("执行脚本"));
        assertFalse(prompt.contains("secret"));
        assertTrue(turn.supervisorReply().contains("公开简介"));
        verify(config).findOrchestratorProfile("allowed");
        verifyNoMoreInteractions(config);
        verify(tasks).findByDispatchKey("conv", "req", 1);
        verify(tasks).findByDispatchKey("conv", "req", 2);
        verifyNoMoreInteractions(tasks);
        assertNoDispatch();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"你会什么", "你能生成哪些文件格式？", "你能分析哪些文件？", "你能运行什么代码？",
            "你能生成PDF吗？", "你能分析Excel文件吗？", "你能生成多少种文件格式？"})
    void deterministicQuestionCannotBeTurnedIntoExecution(String text) {
        var turn = gate.startTurn(text, false, "conv", false);
        new DispatchSubagentTool(context, turn).callAsync(call("allowed", List.of("fake"))).block();
        org.junit.jupiter.api.Assertions.assertNotNull(turn.supervisorReply());
        assertTrue(turn.supervisorReply().contains("公开简介"));
        verifyNoInteractions(model, workspace);
        assertNoDispatch();
    }

    @Test
    void rejectionBeforeWorkspaceWritePreventsArchiveAndSubsequentDispatch() {
        var turn = gate.startTurn("聊聊你的特长", false, "conv", false);
        when(model.generate(anyString(), anyList())).thenReturn("{\"accepted\":false,\"capability\":true}");
        var parameter = call("allowed", List.of());
        assertEquals(ToolResultState.ERROR,
                new WorkspaceWriteFileTool(context, turn).callAsync(parameter).block().getState());
        assertEquals(ToolResultState.ERROR,
                new WorkspaceEditFileTool(context, turn).callAsync(parameter).block().getState());
        new DispatchSubagentTool(context, turn).callAsync(parameter).block();
        verify(model).generate(anyString(), anyList());
        verifyNoInteractions(workspace, config);
        assertNoDispatch();
    }

    @Test
    void unauthorizedTargetCannotReachProfileOrDispatcher() {
        var tool = new DispatchSubagentTool(context, gate.startTurn("你会什么", false, "conv", false));
        assertEquals(ToolResultState.ERROR, tool.callAsync(call("denied", List.of())).block().getState());
        verifyNoInteractions(config, tasks, model);
        assertNoDispatch();
    }

    @Test
    void existingDispatchIsReusedBeforeNewIntake() {
        var existing = new JngAgentSessionEntity();
        existing.setId("s");
        existing.setStatus("running");
        existing.setAgentId("allowed");
        when(tasks.findByDispatchKey("conv", "req", 1)).thenReturn(Optional.of(existing));
        var tool = new DispatchSubagentTool(context, gate.startTurn("上次的任务", false, "conv", false));
        tool.callAsync(call("allowed", List.of())).block();
        assertTrue(context.dispatchedTasks().get(0).alreadyExisted());
        assertEquals(List.of("task_dispatched"), events);
        verifyNoInteractions(config, model, sessions, runner, sandbox);
    }

    @Test
    void concreteTaskPassesOnceAndBindsOnlyAfterAdmission() {
        var turn = gate.startTurn("恒大暴雷", false, "conv", false);
        when(model.generate(anyString(), anyList())).thenReturn("{\"accepted\":true}");
        var skill = new SkillPackage("s", "v", 1, "name", "", "orchestrator", "free", "", List.of());
        var agent = new AgentDefinition("allowed", "助手", "", "model", 0.1, 5, List.of(skill), List.of());
        when(config.findCurrentAgent("allowed")).thenReturn(Optional.of(agent));
        when(catalog.forTask(agent, "model")).thenReturn(agent);
        when(sessions.insertSession(eq("allowed"), eq("model"), eq("执行脚本"), anyString(), any(), any(),
                any(), any(), eq("op"), eq("node"), eq("conv")))
                .thenReturn(new SessionCommandRepository.CreatedSession("s", "run"));
        var queued = new JngAgentSessionEntity();
        queued.setStatus("queued");
        when(tasks.findOwnedSession("s", "conv", "op")).thenReturn(Optional.of(queued));
        new DispatchSubagentTool(context, turn).callAsync(call("allowed", List.of())).block();
        assertEquals(List.of("task_dispatched"), events);
        verify(tasks).bindMessageTask("conv", "message", "s", "allowed", 1);
        verify(dispatcher).tryDispatchPending();
        assertTrue(turn.evaluateTarget("allowed").accepted());
        verify(model).generate(anyString(), anyList());
    }

    private void assertNoDispatch() {
        assertTrue(events.isEmpty());
        assertTrue(context.dispatchedTasks().isEmpty());
        verify(dispatcher, never()).tryDispatchPending();
        verifyNoInteractions(sessions, catalog, runner, sandbox);
    }

    private ToolCallParam call(String id, List<String> refs) {
        Map<String, Object> input = Map.of("subagent_id", id, "task_title", "运行", "task_brief", "执行脚本",
                "reference_artifact_ids", refs);
        var block = ToolUseBlock.builder().name("dispatch_subagent").id("tool").input(input).content("{}").build();
        return ToolCallParam.builder().toolUseBlock(block).input(input).build();
    }
}
