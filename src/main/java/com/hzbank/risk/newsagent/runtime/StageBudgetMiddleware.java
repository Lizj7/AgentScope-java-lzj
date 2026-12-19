package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.exception.ContextBudgetExceededException;
import com.hzbank.risk.newsagent.common.platform.exception.StaleRuntimeExecutionException;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties.ModelBudget;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.harness.agent.middleware.HarnessRuntimeMiddleware;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 在阶段交接和大结果卸载之后，检查实际推理输入。没有已核实窗口时只使用软目标。 */
@Slf4j
@RequiredArgsConstructor
final class StageBudgetMiddleware implements HarnessRuntimeMiddleware {

    /** 仅用于触发无损或可回查的历史整理，不代表任一模型的上下文窗口。 */
    private static final int SOFT_INPUT_TARGET = 32000;
    private final ModelBudget budget;

    /** 【每轮推理前异步回调】只对受控任务生效，不修改原始历史、工具定义或生成选项。 */
    @Override
    public Flux<AgentEvent> onReasoning(Agent agent, RuntimeContext context, ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        var execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || execution.workflowGuard() == null) {
            return next.apply(input);
        }
        int reserve = reserve(input);
        long available = budget == null ? SOFT_INPUT_TARGET : Math.max(0, budget.windowTokens() - reserve);
        var before = StageTokenEstimate.measure(input);
        int tier = tier(before.tokens(), available);
        if (tier == 0) {
            return next.apply(input);
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        ReasoningInput reduced = StageHistoryCompactor.compact(context, input, tier, counts);
        long after = reduced == input ? before.tokens() : StageTokenEstimate.measure(reduced).tokens();
        boolean blocked = budget != null && after > available;
        if (counts.isEmpty() && !blocked && (budget == null || tier < 85)) {
            return next.apply(input);
        }

        var metrics = new LinkedHashMap<String, Object>();
        metrics.put("reason", blocked ? "budget_exceeded" : budget == null ? "soft_target" : "input_pressure");
        metrics.put("threshold_percent", tier);
        metrics.put("window_configured", budget != null);
        metrics.put("input_budget_tokens", available);
        metrics.put("reserved_output_tokens", reserve);
        metrics.put("estimated_tokens_before", before.tokens());
        metrics.put("estimated_tokens_after", after);
        metrics.put("estimated_tool_tokens", before.toolTokens());
        metrics.put("estimated_tokens_saved", before.tokens() - after);
        metrics.put("changes", counts);
        metrics.put("changed_blocks", counts.values().stream().mapToInt(Integer::intValue).sum());
        metrics.put("outcome", blocked ? "blocked" : counts.isEmpty() ? "protected" : "compacted");
        metrics.put("blocked", blocked);
        var event = new PlatformEvent("CONTEXT_COMPACTED", metrics);
        // SDK 流异常时 bufferTimeout 会丢弃未满批的事件。独立落库后再请求模型或终止。
        return Mono.fromRunnable(() -> persistAuditEvent(execution, event))
                .subscribeOn(Schedulers.boundedElastic())
                .thenMany(Flux.defer(() -> blocked
                        ? Flux.error(new ContextBudgetExceededException(after, available, reserve))
                        : next.apply(reduced)));
    }

    /** 审计落库失败时不阻断主流程；但执行权已失效时必须立即中止。 */
    private void persistAuditEvent(RuntimeExecutionContext execution, PlatformEvent event) {
        if (execution.journalService() == null) {
            return;
        }
        try {
            execution.journalService().persistEvents(execution.sessionId(), execution.runId(), List.of(event));
        } catch (StaleRuntimeExecutionException stale) {
            throw stale;
        } catch (RuntimeException failure) {
            log.warn("上下文预算审计事件落库失败，run={}，异常类型={}",
                    execution.runId(), failure.getClass().getSimpleName());
        }
    }

    /** 以实际生成上限和配置预留中的较大值计算可用输入量。 */
    private int reserve(ReasoningInput input) {
        int tokens = budget == null ? 0 : budget.reserveTokens();
        if (input.options() != null) {
            Integer output = input.options().getMaxTokens();
            Integer completion = input.options().getMaxCompletionTokens();
            tokens = Math.max(tokens, output == null ? 0 : output);
            tokens = Math.max(tokens, completion == null ? 0 : completion);
        }
        return tokens;
    }

    /** 以扣除预留输出后的预算为分母，使用整数比较避免边界舍入。 */
    static int tier(long tokens, long available) {
        if (tokens * 100 >= available * 85) {
            return 85;
        }
        if (tokens * 100 >= available * 75) {
            return 75;
        }
        return tokens * 100 >= available * 60 ? 60 : 0;
    }
}
