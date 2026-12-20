package com.hzbank.risk.newsagent.service.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.WorkflowIntakeGateProperties;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository.AgentOrchestratorProfile;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService.IntakeDecision;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import io.agentscope.core.message.Msg;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WorkflowIntakeGateServiceTest {

    private static final String WORKFLOW_AGENT_ID = "agent-controlled-workflow";
    private static final String FREE_AGENT_ID = "agent-free-mode";

    private static final String WORKFLOW_MARKDOWN = """
            ---
            name: demo-workflow-orchestrator
            workflow:
              version: 1
              initial: stage_one
              stages:
                stage_one:
                  next: [stage_done]
                  exit_requires:
                    tools: [tool_a]
                    stage_output: true
                stage_done:
                  terminal: true
                  exit_requires:
                    stage_output: true
            ---
            # 专职工作流总控
            对用户输入的具体对象执行多阶段核查与报告输出。
            """;

    private static final String FREE_MARKDOWN = """
            ---
            name: demo-free-orchestrator
            ---
            # 自由对话总控
            按需协助用户处理临时分析任务。
            """;

    private WorkflowIntakeGateProperties properties;
    private PlatformProperties platformProperties;
    private RuntimeConfigurationRepository configurationRepository;
    private WorkflowManifestValidator workflowValidator;
    private ChatModel chatModel;
    private WorkflowIntakeGateService service;

    @BeforeEach
    void setUp() {
        properties = new WorkflowIntakeGateProperties();
        properties.setEnabled(true);
        properties.setMaxLlmCheckChars(120);
        properties.setLlmTimeoutMs(3000L);

        platformProperties = new PlatformProperties();
        platformProperties.setLlmModel("deepseek-chat");

        configurationRepository = mock(RuntimeConfigurationRepository.class);
        workflowValidator = new WorkflowManifestValidator();
        chatModel = mock(ChatModel.class);

        AgentOrchestratorProfile workflowProfile =
                new AgentOrchestratorProfile(
                        WORKFLOW_AGENT_ID,
                        "专职分析工作流智能体",
                        "对指定事件或主体执行多阶段深度核查与报告产出",
                        "demo-workflow-orchestrator",
                        "多阶段事件分析总控流程",
                        WORKFLOW_MARKDOWN);
        AgentOrchestratorProfile freeProfile =
                new AgentOrchestratorProfile(
                        FREE_AGENT_ID,
                        "自由模式助手",
                        "自由执行代码与脚本问答",
                        "demo-free-orchestrator",
                        "自由对话编排",
                        FREE_MARKDOWN);

        when(configurationRepository.findOrchestratorProfile(WORKFLOW_AGENT_ID))
                .thenReturn(Optional.of(workflowProfile));
        when(configurationRepository.findOrchestratorProfile(FREE_AGENT_ID))
                .thenReturn(Optional.of(freeProfile));

        service =
                new WorkflowIntakeGateService(
                        properties,
                        platformProperties,
                        configurationRepository,
                        workflowValidator,
                        chatModel,
                        new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "你好",
            "你好！",
            "  您好  ",
            "hello!",
            "Hi~",
            "在吗？",
            "在不在?",
            "谢谢",
            "感谢。",
            "测试",
            "test",
            "1",
            "？",
            "???",
            "   "
    })
    void deterministicFastFilterRejectsGreetingsAndPunctuationWithoutLlmCall(String input) {
        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, input, false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertFalse(decision.accepted());
        assertEquals("专职分析工作流智能体", decision.targetAgentName());
        verifyNoInteractions(chatModel);
    }

    @Test
    void attachmentsBypassGateImmediatelyWithoutLlmCall() {
        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "你好", true, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        verifyNoInteractions(chatModel);
    }

    @Test
    void longTextBypassesLlmCheckWithZeroExtraLatency() {
        String longNews = "某大型制造企业今日发布重大公告，拟对其核心子公司开展债务重组并暂停多条产线生产。".repeat(4);
        assertTrue(longNews.length() > properties.getMaxLlmCheckChars());

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, longNews, false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        verifyNoInteractions(chatModel);
    }

    @Test
    void freeModeAgentBypassesGateWithoutLlmCall() {
        IntakeDecision decision = service.evaluate(FREE_AGENT_ID, "你好", false, "conv-1");

        assertFalse(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        verifyNoInteractions(chatModel);
    }

    @Test
    void shortConcreteEventAcceptedByLightweightLlm() {
        when(chatModel.generate(anyString(), anyList()))
                .thenReturn("{\"accepted\": true, \"reason\": \"包含具体待分析事件\"}");

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "恒大暴雷事件影响", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        assertEquals("包含具体待分析事件", decision.reason());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Msg>> messagesCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatModel).generate(anyString(), messagesCaptor.capture());
        String prompt = messagesCaptor.getValue().get(0).getTextContent();
        assertTrue(prompt.contains("专职分析工作流智能体"));
        assertTrue(prompt.contains("对指定事件或主体执行多阶段深度核查与报告产出"));
        assertTrue(prompt.contains("多阶段事件分析总控流程"));
        assertTrue(prompt.contains("恒大暴雷事件影响"));
    }

    @Test
    void shortChitchatRejectedByLightweightLlmEvenWithMarkdownFence() {
        when(chatModel.generate(anyString(), anyList()))
                .thenReturn("```json\n{\"accepted\": false, \"reason\": \"泛泛询问能力无具体对象\"}\n```");

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "你能帮我做什么呀", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertFalse(decision.accepted());
        assertEquals("泛泛询问能力无具体对象", decision.reason());
    }

    @Test
    void llmTimeoutStrictlyFailsOpen() {
        properties.setLlmTimeoutMs(150L);
        when(chatModel.generate(anyString(), anyList()))
                .thenAnswer(
                        invocation -> {
                            Thread.sleep(1000L);
                            return "{\"accepted\": false, \"reason\": \"迟到响应\"}";
                        });

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "霍尔木兹海峡关闭", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        assertTrue(decision.reason().contains("超时"));
    }

    @Test
    void llmExceptionStrictlyFailsOpen() {
        when(chatModel.generate(anyString(), anyList()))
                .thenThrow(new IllegalStateException("LLM gateway unavailable"));

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "荣梓杉被捕", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        assertTrue(decision.reason().contains("异常"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "这不是JSON",
            "{\"reason\":\"缺少accepted字段\"}",
            "{\"accepted\":\"false\",\"reason\":\"类型不是布尔\"}"
    })
    void malformedOrInvalidLlmJsonStrictlyFailsOpen(String badResponse) {
        when(chatModel.generate(anyString(), anyList())).thenReturn(badResponse);

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "某企业突发违约", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
    }

    @Test
    void disabledGatePassesThroughWithoutAnyLookupOrLlmCall() {
        properties.setEnabled(false);

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "你好", false, "conv-1");

        assertFalse(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        verify(configurationRepository, never()).findOrchestratorProfile(anyString());
        verifyNoInteractions(chatModel);
    }

    @Test
    void gateExecutorUsesBoundedQueueAndFailsOpenWhenRejected() {
        Object executorField = ReflectionTestUtils.getField(service, "gateExecutor");
        assertTrue(executorField instanceof ThreadPoolExecutor);
        ThreadPoolExecutor pool = (ThreadPoolExecutor) executorField;
        assertTrue(pool.getQueue() instanceof ArrayBlockingQueue);
        assertEquals(64, pool.getQueue().remainingCapacity() + pool.getQueue().size());

        ExecutorService saturatedExecutor = mock(ExecutorService.class);
        when(saturatedExecutor.submit(org.mockito.ArgumentMatchers.<java.util.concurrent.Callable<String>>any()))
                .thenThrow(new RejectedExecutionException("queue full"));
        ReflectionTestUtils.setField(service, "gateExecutor", saturatedExecutor);

        IntakeDecision decision = service.evaluate(WORKFLOW_AGENT_ID, "某企业突发违约", false, "conv-1");

        assertTrue(decision.controlledWorkflow());
        assertTrue(decision.accepted());
        assertTrue(decision.reason().contains("队列已满"));

        // 还原并验证 shutdown 不泄漏线程
        ReflectionTestUtils.setField(service, "gateExecutor", pool);
        service.shutdown();
        assertTrue(pool.isShutdown());
    }
}
