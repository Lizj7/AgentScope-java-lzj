package com.hzbank.risk.newsagent.runtime.supervisor;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 主智能体基础联网检索工具：{@code web_search} —— 直接调用平台 {@code ExternalWebSearchService} 检索公开最新资讯。
 */
public final class SupervisorWebSearchTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    public SupervisorWebSearchTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("supervisor_web_search")
                        .description(
                                "Search public web & Chinese news sources for up-to-date facts, breaking news, or quick background verification without spawning a heavy sub-agent.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "query",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description", "Search query keywords."),
                                                        "recency",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Optional recency filter: day, week, month, year."),
                                                        "limit",
                                                                Map.of(
                                                                        "type", "integer",
                                                                        "description",
                                                                                "Max number of results (default 6, max 15).")),
                                        "required", List.of("query")))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】执行免 Key 公开新闻/网页检索并返回结构化参考列表。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            Map<String, Object> input = parameter.getInput();
            String query = SupervisorToolSupport.str(input, "query");
            String recency = SupervisorToolSupport.str(input, "recency");
            Integer limit = SupervisorToolSupport.intOrNull(input, "limit");
            Map<String, Object> result =
                    ctx.webSearchService().searchWeb(query, recency.isBlank() ? null : recency, limit == null ? 6 : limit);
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), result));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "联网检索失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】只读联网查询工具，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Read-only public web search."));
    }
}
