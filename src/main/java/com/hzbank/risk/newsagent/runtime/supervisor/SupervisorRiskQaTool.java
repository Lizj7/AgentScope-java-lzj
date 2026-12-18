package com.hzbank.risk.newsagent.runtime.supervisor;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 主智能体 AIGC 风险问答工具：{@code risk_qa} —— 调用 AIGC 中间站问答接口（AIGCS001 + AIGCQ006 SSE 长连接）
 * 返回专业风险领域答案文本。
 */
@Slf4j
public final class SupervisorRiskQaTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public SupervisorRiskQaTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("supervisor_risk_qa")
                        .description(
                                "Ask the AIGC risk QA system a professional question about credit risk, market risk, "
                                        + "operational risk, or any banking risk domain. Returns an authoritative answer "
                                        + "from the internal knowledge base. Use this when the user asks a specific "
                                        + "risk-related question that requires expert-level domain knowledge rather than "
                                        + "general web search.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "query",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "The risk-related question to ask.")),
                                        "required", List.of("query")))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /**
     * 【响应式异步工具调用 | 返回 Mono】执行 AIGC 风险问答并返回答案文本。
     * <p>RiskQaService.ask() 为阻塞式 HTTP 调用（SSE 长连接最长 120s），
     * 通过 {@link Schedulers#boundedElastic()} 调度至弹性线程池执行，避免阻塞 Reactor 事件循环线程。
     */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        String query = SupervisorToolSupport.str(parameter.getInput(), "query");
        if (query.isBlank()) {
            log.warn("[风险问答工具] query 为空，拒绝调用 conversationId={} requestId={}",
                    ctx.conversationId(), ctx.requestId());
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "query 不能为空"));
        }
        String token = ctx.token();
        String operNo = ctx.operNo();
        long startMs = System.currentTimeMillis();
        log.info("[风险问答工具] 开始调用 conversationId={} requestId={} operNo={} queryLength={} query={}",
                ctx.conversationId(), ctx.requestId(), operNo, query.length(), truncate(query, 200));
        return Mono.fromCallable(
                        () -> {
                            String answer = ctx.riskQaService().ask(query, token, operNo);
                            log.info("[风险问答工具] 调用成功 conversationId={} requestId={} costMs={} answerLength={}",
                                    ctx.conversationId(), ctx.requestId(),
                                    System.currentTimeMillis() - startMs,
                                    answer == null ? 0 : answer.length());
                            Map<String, Object> result = new LinkedHashMap<>();
                            result.put("query", query);
                            result.put("answer", answer);
                            return SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), result);
                        })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(
                        e -> {
                            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                            log.error("[风险问答工具] 调用失败 conversationId={} requestId={} costMs={} error={}",
                                    ctx.conversationId(), ctx.requestId(),
                                    System.currentTimeMillis() - startMs, msg, e);
                            return Mono.just(
                                    SupervisorToolSupport.error(parameter, getName(), ctx.objectMapper(), "风险问答失败: " + msg));
                        });
    }

    /** 【响应式异步权限校验 | 返回 Mono】只读问答工具，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Read-only risk QA query."));
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
