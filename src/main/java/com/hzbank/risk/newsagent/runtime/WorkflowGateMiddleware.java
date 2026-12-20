package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.runtime.ToolBatchSupport.Denied;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard.TransitionPreview;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.middleware.HarnessRuntimeMiddleware;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static com.hzbank.risk.newsagent.runtime.ToolBatchSupport.argument;

/** 受控工作流的批次预检和跨轮纠正。所有会话状态均来自当前运行上下文。 */
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
final class WorkflowGateMiddleware implements HarnessRuntimeMiddleware {

    private static final Set<String> READ_ONLY = Set.of("read_file", "ReadStageResult", "ReadStageInput",
            "GetCurrentTime", "get_current_time", "task_list_work_files", "task_read_json_page", "task_filter_json");
    private static final Set<String> PREPARATION = Set.of("write_file", "edit_file", "execute");

    private final SandboxScriptGuardMiddleware scriptGuard;

    /** 未启用沙箱脚本约束时沿用原有工作流门禁。 */
    WorkflowGateMiddleware() {
        this(null);
    }

    /** 【响应式推理前回调】只给本次模型请求附加纠正指令，不写入 SDK 消息历史。 */
    @Override
    public Flux<AgentEvent> onReasoning(Agent agent, RuntimeContext context, ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        var execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || execution.workflowGuard() == null) {
            return next.apply(input);
        }
        WorkflowGuard guard = execution.workflowGuard();
        TransitionPreview lock = refreshLock(guard, context.getAgentState());
        if (lock == null) {
            return next.apply(input);
        }
        var details = lock.details(guard.state().getCurrentStage(), guard.pendingGateRejection().requestedStage());
        // 目标来自模型参数，不允许其闭合纠正指令标签。
        String correction = "<workflow-gate-correction>\n"
                + execution.objectMapper().valueToTree(details).toString().replace("<", "\\u003c")
                + "\n</workflow-gate-correction>";
        List<Msg> messages = new ArrayList<>(input.messages());
        int index = 0;
        while (index < messages.size() && messages.get(index).getRole() != MsgRole.SYSTEM) {
            index++;
        }
        if (index == messages.size()) {
            messages.add(0, Msg.builder().role(MsgRole.SYSTEM).name("system").textContent(correction).build());
        } else {
            Msg original = messages.get(index);
            List<ContentBlock> content = new ArrayList<>(original.getContent());
            content.add(TextBlock.builder().text(correction).build());
            messages.set(index, original.withContent(content));
        }
        return next.apply(new ReasoningInput(messages, input.tools(), input.options()));
    }

    /** 非缺项拒绝也按最新证据判断允许执行的纠正操作。 */
    private TransitionPreview refreshLock(WorkflowGuard guard, AgentState state) {
        guard.refreshGateRejection(state);
        var pending = guard.pendingGateRejection();
        return pending == null ? null : guard.previewTransition(pending.requestedStage(), state, false);
    }

    /** 【响应式工具批次回调】先补全拒绝回执，剩余调用仅派发一次，避免覆盖 SDK 的批次结果。 */
    @Override
    public Flux<AgentEvent> onActing(Agent agent, RuntimeContext context, ActingInput input,
            Function<ActingInput, Flux<AgentEvent>> next) {
        var execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || execution.workflowGuard() == null || input.toolCalls() == null) {
            return next.apply(input);
        }
        AgentState state = context.getAgentState();
        List<ToolUseBlock> allowed = new ArrayList<>();
        List<Denied> denied = new ArrayList<>();
        filter(input.toolCalls(), execution.workflowGuard(), state, allowed, denied);
        if (denied.isEmpty()) {
            return next.apply(input);
        }
        List<String> deniedTools = denied.stream().map(item -> item.call().getName()).toList();
        Object code = denied.get(0).details() == null ? "-" : denied.get(0).details().getOrDefault("code", "-");
        log.warn("[工作流门禁] 拦截工具调用 currentStage={} deniedCount={} deniedTools={} code={}",
                execution.workflowGuard().state().getCurrentStage(), denied.size(), deniedTools, code);
        return ToolBatchSupport.dispatch(agent, state, execution, allowed, denied,
                "blocked_by_workflow_gate", execution::recordGateRejectedEvent, next);
    }

    /** 按原始顺序预检。拒绝点之前的调用保留，之后只允许回查。 */
    private void filter(List<ToolUseBlock> calls, WorkflowGuard guard, AgentState state,
            List<ToolUseBlock> allowed, List<Denied> denied) {
        TransitionPreview lock = refreshLock(guard, state);
        String current = guard.state().getCurrentStage();
        Map<String, Object> locked = lock == null ? null
                : lock.details(current, guard.pendingGateRejection().requestedStage());
        Set<String> loaded = lock == null ? Set.of()
                : loadedSkillIds(state, guard.state().getStageStartedAtContextIndex());
        boolean published = false;
        Map<String, Object> stop = null;
        for (ToolUseBlock call : calls) {
            String name = call.getName();
            if (READ_ONLY.contains(name)) {
                allowed.add(call);
            } else if (stop != null) {
                denied.add(new Denied(call, stop));
            } else if ("PublishStageResult".equals(name)) {
                String requested = argument(call, "stage_code").strip();
                if (PublishStageResultTool.matchesCurrentStage(guard, requested)) {
                    published = true;
                    allowed.add(call);
                } else {
                    stop = PublishStageResultTool.mismatch(guard, requested, state);
                    if (lock == null) {
                        allowed.add(call);
                    } else {
                        denied.add(new Denied(call, stop));
                    }
                }
            } else if ("UpdateStage".equals(name)) {
                String target = argument(call, "stage_code");
                TransitionPreview preview = guard.previewTransition(target, state, published);
                if (lock != null && (!preview.accepted() || current.equals(target))) {
                    stop = preview.accepted() ? locked : preview.details(current, target);
                    denied.add(new Denied(call, stop));
                } else {
                    // 首次拒绝必须由真实工具置位检查点并返回 ERROR。
                    allowed.add(call);
                    if (!preview.accepted()) {
                        stop = preview.details(current, target);
                    } else if (!current.equals(target)) {
                        // 不把上一阶段的发布和工具证据挪用到同批的下一次推进。
                        guard = guard.previewAfterTransition(target, state, published);
                        current = target;
                        published = false;
                    }
                }
            } else if (lock == null || permitsCorrection(call, lock, loaded)
                    || (lock.missingStageOutput() && scriptGuard != null
                    && scriptGuard.permitsValidation(call, state, guard))) {
                allowed.add(call);
            } else {
                denied.add(new Denied(call, locked));
            }
        }
    }

    /** 仅缺产物时禁止准备操作。尚缺工具或交互时允许当前阶段的准备和补证。 */
    private boolean permitsCorrection(ToolUseBlock call, TransitionPreview lock, Set<String> loaded) {
        String name = call.getName();
        boolean needsWork = !lock.missingTools().isEmpty() || !lock.missingInteractions().isEmpty();
        if (LoadPinnedSkillTool.TOOL_NAME.equals(name)) {
            return needsWork && (loaded.isEmpty() || loaded.contains(argument(call, "skillId")));
        }
        return needsWork && (PREPARATION.contains(name)
                || ("RequestHumanInput".equals(name) && !lock.missingInteractions().isEmpty())
                || lock.missingTools().contains(name)
                || lock.missingTools().contains(WorkflowGuard.shortToolName(name)));
    }

    /** 仅信任阶段边界后的成功回执。推进同批的加载调用可能在边界前的 assistant 消息中。 */
    private Set<String> loadedSkillIds(AgentState state, int boundary) {
        Set<String> loaded = new HashSet<>();
        for (var success : ToolBatchSupport.successes(state, boundary)) {
            if (LoadPinnedSkillTool.TOOL_NAME.equals(success.call().getName())) {
                String skill = argument(success.call(), "skillId");
                if (!skill.isBlank()) {
                    loaded.add(skill);
                }
            }
        }
        return loaded;
    }
}
