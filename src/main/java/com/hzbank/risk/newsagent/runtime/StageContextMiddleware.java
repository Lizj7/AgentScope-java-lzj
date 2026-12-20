package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.harness.agent.middleware.HarnessRuntimeMiddleware;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 仅缩短发给模型的历史。完整 SDK 上下文继续用于门禁、审核、回查和检查点恢复。 */
@Slf4j
@RequiredArgsConstructor
final class StageContextMiddleware implements HarnessRuntimeMiddleware {

    private final int dataBudget;

    /** 【响应式推理前回调】从检查点已有的阶段边界重建输入，不向 AgentState 追加摘要。 */
    @Override
    public Flux<AgentEvent> onReasoning(Agent agent, RuntimeContext context, ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        RuntimeExecutionContext execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || execution.workflowGuard() == null) {
            return next.apply(input);
        }
        WorkflowState workflow = execution.workflowGuard().state();
        List<Msg> history = context.getAgentState().getContext();
        int boundary = workflow.getStageStartedAtContextIndex();
        if (workflow.getVisitedStages().size() < 2 || boundary < 1 || boundary > history.size()) {
            return next.apply(input);
        }
        // 门禁记录的是执行工具时的消息数，可能已有同轮工具返回。必须从整组 assistant 开始保留。
        int start = boundary - 1;
        while (start > 0 && history.get(start).getRole() == MsgRole.TOOL) {
            start--;
        }
        Msg transition = history.get(start);
        if (transition.getRole() != MsgRole.ASSISTANT || transition.getId() == null) {
            return next.apply(input);
        }
        ReasoningInput projected = input;
        try {
            projected = project(input, execution, workflow, transition, history.subList(0, start),
                    StageToolHistory.controlledTools(context));
        } catch (JsonProcessingException exception) {
            log.warn("Unable to encode stage context for session {}, retaining original messages",
                    execution.sessionId());
        }
        return next.apply(projected);
    }

    /** 通过消息 ID 对齐可能额外带系统提示的推理输入。边界或历史回执不完整时保留原请求。 */
    private ReasoningInput project(ReasoningInput input, RuntimeExecutionContext execution, WorkflowState workflow,
            Msg transition, List<Msg> previous, java.util.Set<String> controlled)
            throws JsonProcessingException {
        ObjectMapper mapper = execution.objectMapper();
        List<Msg> messages = input.messages();
        int start = 0;
        while (start < messages.size() && !transition.getId().equals(messages.get(start).getId())) {
            start++;
        }
        if (start >= messages.size() || messages.get(start).getRole() != MsgRole.ASSISTANT) {
            return input;
        }
        Map<String, StagePublication> published = new LinkedHashMap<>();
        for (var publication : StagePublication.accepted(previous, mapper)) {
            published.put(publication.stage(), publication);
        }
        for (String stage : workflow.getVisitedStages()) {
            if (!stage.equals(workflow.getCurrentStage()) && !published.containsKey(stage)) {
                // 无需发布产物的阶段可能只通过历史传递事实，不做有损裁剪。
                return input;
            }
        }
        List<Map<String, Object>> summaries = new ArrayList<>();
        for (StagePublication publication : published.values()) {
            summaries.add(publication.handoff(mapper, dataBudget / published.size(), execution.sandboxWorkspaceRoot()));
        }
        return attachHandoff(messages, start, mapper, workflow, summaries, input, controlled);
    }

    /** 将摘要附加在本次推进的工具回执中，避免把模型生成的历史内容提升为系统指令。 */
    private ReasoningInput attachHandoff(List<Msg> messages, int start, ObjectMapper mapper, WorkflowState workflow,
            List<Map<String, Object>> summaries, ReasoningInput input, java.util.Set<String> controlled)
            throws JsonProcessingException {
        List<Msg> result = new ArrayList<>();
        boolean keepReview = false;
        for (Msg msg : messages.subList(0, start)) {
            if (msg.getRole() == MsgRole.ASSISTANT) {
                keepReview = msg.getContentBlocks(ToolUseBlock.class).stream()
                        .anyMatch(tool -> "RequestHumanInput".equals(tool.getName())
                                || controlled.contains(tool.getName()));
            }
            // 旧阶段的自动续跑提示携带当时的缺项，不能继续作为用户指令。
            boolean user = msg.getRole() == MsgRole.USER && !"workflow_guard".equals(msg.getName());
            if (msg.getRole() == MsgRole.SYSTEM || user || keepReview) {
                result.add(msg);
            }
        }
        // 同一轮可能还调用了加载新 SKILL 的工具，整组保留，避免孤立 tool 消息。
        result.add(messages.get(start));
        for (int i = start + 1; i < messages.size() && messages.get(i).getRole() == MsgRole.TOOL; i++) {
            Msg msg = messages.get(i);
            List<ContentBlock> blocks = new ArrayList<>(msg.getContent());
            for (int j = 0; j < blocks.size(); j++) {
                if (!(blocks.get(j) instanceof ToolResultBlock tool) || !"UpdateStage".equals(tool.getName())) {
                    continue;
                }
                boolean paired = messages.get(start).getContentBlocks(ToolUseBlock.class).stream()
                        .anyMatch(call -> tool.getId().equals(call.getId()) && tool.getName().equals(call.getName()));
                if (!paired) {
                    continue;
                }
                var receipt = StagePublication.acceptedReceipt(tool, mapper);
                if (!(receipt instanceof ObjectNode value)
                        || !receipt.path("current_stage").asText().equals(workflow.getCurrentStage())) {
                    continue;
                }
                value.set("previous_stage_results", mapper.valueToTree(summaries));
                blocks.set(j, ToolResultBlock.builder().name(tool.getName()).id(tool.getId())
                        .metadata(tool.getMetadata()).state(tool.getState())
                        .output(TextBlock.builder().text(mapper.writeValueAsString(value)).build()).build());
                result.add(msg.withContent(blocks));
                result.addAll(messages.subList(i + 1, messages.size()));
                log.debug("Stage {} reasoning context: {} -> {} messages", workflow.getCurrentStage(),
                        messages.size(), result.size());
                return new ReasoningInput(result, input.tools(), input.options());
            }
            result.add(msg);
        }
        return input;
    }
}
