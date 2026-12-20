package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import com.hzbank.risk.newsagent.runtime.ToolBatchSupport.Denied;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.state.AgentState;
import io.agentscope.harness.agent.middleware.HarnessRuntimeMiddleware;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.hzbank.risk.newsagent.runtime.ToolBatchSupport.argument;

/** 保护沙箱内的绑定资源，阻断替代校验，并根据本阶段工具回执核准发布。 */
@Slf4j
final class SandboxScriptGuardMiddleware implements HarnessRuntimeMiddleware {
    private final SandboxScriptPolicy policy;

    /** 每个智能体只使用自身绑定快照提供的脚本清单。 */
    SandboxScriptGuardMiddleware(String workspaceRoot, Map<String, List<String>> officialValidationScriptsBySkill) {
        this.policy = new SandboxScriptPolicy(workspaceRoot, officialValidationScriptsBySkill);
    }

    /** 【响应式工具批次回调】当前批次尚无执行回执，不能把本批 execute 当成成功证据。 */
    @Override
    public Flux<AgentEvent> onActing(Agent agent, RuntimeContext context, ActingInput input,
            Function<ActingInput, Flux<AgentEvent>> next) {
        var execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || input.toolCalls() == null) {
            return next.apply(input);
        }
        AgentState state = context.getAgentState();
        WorkflowGuard guard = execution.workflowGuard();
        List<ToolUseBlock> allowed = new ArrayList<>();
        List<Denied> denied = new ArrayList<>();
        SandboxScriptPolicy.ValidationEvidence evidence = null;
        for (ToolUseBlock call : input.toolCalls()) {
            var inspection = policy.inspect(call);
            if (inspection.readOnlyViolation()) {
                denied.add(deny(call, "skill_directory_read_only", "绑定的 skills/ 目录只读。",
                        policy.officialScripts(), "请将工作文件写入 work/ 目录。"));
            } else if (inspection.substitute()) {
                denied.add(deny(call, "substitute_validation_script_forbidden", "禁止自编或运行替代校验脚本。",
                        policy.officialScripts(), commands(policy.officialScripts())));
            } else if (guard != null && "PublishStageResult".equals(call.getName())
                    && PublishStageResultTool.matchesCurrentStage(guard, argument(call, "stage_code").strip())) {
                if (evidence == null) {
                    evidence = policy.evidence(state, guard.state().getStageStartedAtContextIndex(),
                            input.toolCalls(), guard.state().getCurrentStage());
                }
                String raw = PublishStageResultTool.extractArtifactFileRef(call.getInput());
                String ref = policy.resolveWorkJsonRelative(raw);
                var missing = evidence.missingScripts();
                var mismatched = evidence.mismatchedScripts(ref);
                if (!raw.isEmpty() && ref == null) {
                    // 非法引用由发布工具拒绝，统一返回 invalid_stage_artifact_file。
                    allowed.add(call);
                } else if (!missing.isEmpty()) {
                    denied.add(deny(call, "official_validation_script_required", "当前阶段尚未通过全部正式校验。",
                            missing, commands(missing)));
                } else if (!mismatched.isEmpty()) {
                    denied.add(deny(call, "artifact_not_validated", "发布文件与正式脚本校验的目标不一致。",
                            mismatched, "请先用正式脚本校验该目标文件 " + ref + "。 " + commands(mismatched)));
                } else {
                    allowed.add(call);
                }
            } else {
                allowed.add(call);
            }
        }
        if (denied.isEmpty()) {
            return next.apply(input);
        }
        List<String> deniedTools = denied.stream().map(item -> item.call().getName()).toList();
        Object code = denied.get(0).details() == null ? "-" : denied.get(0).details().getOrDefault("code", "-");
        log.warn("[脚本门禁] 拦截工具调用 currentStage={} deniedCount={} deniedTools={} code={}",
                guard == null ? "-" : guard.state().getCurrentStage(), denied.size(), deniedTools, code);
        return ToolBatchSupport.dispatch(agent, state, execution, allowed, denied,
                "blocked_by_script_guard", payload -> audit(execution, payload), next);
    }

    /** 仅允许在工作流缺产物锁定期间补跑当前已加载且仍欠缺的正式校验。 */
    boolean permitsValidation(ToolUseBlock call, AgentState state, WorkflowGuard guard) {
        // 工作流仅缺产物时不开放复合命令、重定向或命令替换。
        if (!"execute".equals(call.getName())
                || !argument(call, "command").matches("[a-zA-Z0-9_./ =:'\"-]+")) {
            return false;
        }
        var inspection = policy.inspect(call);
        if (inspection.executed().isEmpty()) {
            return false;
        }
        var evidence = policy.evidence(state, guard.state().getStageStartedAtContextIndex(), List.of(),
                guard.state().getCurrentStage());
        var missing = evidence.missingScripts();
        for (String script : inspection.executed()) {
            if (missing.contains(script)) {
                return true;
            }
            // 缺产物锁定期间也允许纠正校验目标，仍限于已加载的正式脚本。
            for (String ref : inspection.validatedTargets().get(script)) {
                if (evidence.mismatchedScripts(ref).contains(script)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 提供精确脚本路径，具体入参仍按发布的 SKILL 要求填写。 */
    private String commands(List<String> scripts) {
        return "按 SKILL 要求补齐参数，逐一运行并等待退出码为 0 后再发布：\n"
                + scripts.stream().map(path -> "python3 " + path).collect(Collectors.joining("\n"));
    }

    /** 拒绝回执和审计共享不含命令正文的结构化详情。 */
    private Denied deny(ToolUseBlock call, String code, String message, List<String> scripts, String action) {
        return new Denied(call, Map.of("code", code, "message", message,
                "official_scripts", scripts, "action_required", action));
    }

    /** 【响应式回执异步调度】审计失败不影响拦截及后续回执投递。 */
    private void audit(RuntimeExecutionContext execution, Map<String, Object> payload) {
        if (execution.journalService() == null) {
            return;
        }
        try {
            execution.journalService().persistEvents(execution.sessionId(), execution.runId(),
                    List.of(new PlatformEvent("SANDBOX_SCRIPT_GUARD_BLOCKED", payload)));
        } catch (RuntimeException failure) {
            log.warn("脚本门禁审计失败，run={}，异常类型={}", execution.runId(), failure.getClass().getSimpleName());
        }
    }
}
