package com.hzbank.risk.newsagent.aop.aspect;

import com.hzbank.risk.newsagent.util.MdcScope;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.entity.platform.JngMcpInvokeRecordEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngMcpInvokeRecordMapper;
import com.hzbank.risk.newsagent.runtime.McpClientFactory;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * MCP tool 调用留痕切面：拦截 {@link McpToolInvoke} 标注的方法，从方法入参提取 sessionId
 * （LLM 按 system prompt 提示回传，MCP server 透传到 REST body；header 仅作直连场景 fallback），
 * 序列化入参/出参后静默落库 jng_mcp_invoke_record。
 *
 * <p>对齐 {@code ImageParseService.saveLogQuietly} 模式：落库失败仅记 error 日志，绝不向主流程抛异常。
 */
@Aspect
@Component
@RequiredArgsConstructor
public class McpToolInvokeAspect {

    private static final Logger LOGGER = LoggerFactory.getLogger(McpToolInvokeAspect.class);

    /** 入参/出参 JSON 最大长度（mediumtext 上限内的安全余量）。 */
    private static final int BODY_MAX_LEN = 60000;

    /** 错误信息最大长度（对应表 error_message varchar(2000)）。 */
    private static final int ERROR_MESSAGE_MAX_LEN = 2000;

    private final JngMcpInvokeRecordMapper recordMapper;

    private final ObjectMapper objectMapper;

    /** 在 MCP 调用及审计写入期间绑定三级标识。 */
    @Around("@annotation(mcpToolInvoke)")
    public Object around(ProceedingJoinPoint joinPoint, McpToolInvoke mcpToolInvoke) throws Throwable {
        long startMs = System.currentTimeMillis();
        ServletRequestAttributes attributes = currentRequestAttributes();
        Object[] args = joinPoint.getArgs();
        // sessionId 主通道：从方法入参提取（LLM 按 system prompt 提示在 tool arguments 中回传，
        // MCP server 透传到 REST body）；外部 MCP server 回调不透传 agent→server 的 header，
        // 故 header 仅作直连场景 fallback。conversationId/runId 本期不传（header fallback）。
        String sessionId = extractSessionId(args);
        if (sessionId == null) {
            sessionId = headerValue(attributes, McpClientFactory.HEADER_AGENT_SESSION_ID);
        }
        String conversationId = headerValue(attributes, McpClientFactory.HEADER_CONVERSATION_ID);
        String runId = headerValue(attributes, McpClientFactory.HEADER_AGENT_RUN_ID);
        try (MdcScope ignored = MdcScope.callback(conversationId, sessionId, runId)) {
            String urlPath = attributes == null ? null : attributes.getRequest().getRequestURI();
            String methodName = methodSignatureOf(joinPoint);
            String requestBodyJson = serializeArgs(args);

            Object result = null;
            boolean success = false;
            String errorMessage = null;
            try {
                result = joinPoint.proceed();
                success = true;
                return result;
            } catch (Throwable throwable) {
                errorMessage = throwable.getMessage();
                throw throwable;
            } finally {
                saveQuietly(
                        buildRecord(
                                conversationId,
                                sessionId,
                                runId,
                                methodName,
                                urlPath,
                                requestBodyJson,
                                serializeBody(result),
                                success,
                                errorMessage,
                                startMs));
            }
        }
    }

    /** 构建留痕实体公共字段；落库在 saveQuietly 中完成。 */
    private JngMcpInvokeRecordEntity buildRecord(
            String conversationId,
            String sessionId,
            String runId,
            String methodName,
            String urlPath,
            String requestBody,
            String responseBody,
            boolean success,
            String errorMessage,
            long startMs) {
        JngMcpInvokeRecordEntity entity = new JngMcpInvokeRecordEntity();
        entity.setConversationId(conversationId);
        entity.setSessionId(sessionId);
        entity.setRunId(runId);
        entity.setMethodName(methodName);
        entity.setUrlPath(urlPath);
        entity.setRequestBody(requestBody);
        entity.setResponseBody(responseBody);
        entity.setExecutionStatus(success ? "success" : "failed");
        entity.setErrorMessage(truncate(errorMessage, ERROR_MESSAGE_MAX_LEN));
        entity.setCostMs(System.currentTimeMillis() - startMs);
        entity.setCreatedAt(LocalDateTime.now());
        return entity;
    }

    /** 静默落库：写库失败仅记 error 日志，绝不向上抛，避免影响主流程结果/异常。 */
    private void saveQuietly(JngMcpInvokeRecordEntity entity) {
        try {
            recordMapper.insert(entity);
        } catch (Exception e) {
            LOGGER.error(
                    "[MCP-INVOKE-LOG] 留痕写入 jng_mcp_invoke_record 失败 method={}",
                    entity.getMethodName(),
                    e);
        }
    }

    /** 当前请求上下文；非 Web 线程（如单测）返回 null，ID 留空并打 warn。 */
    private ServletRequestAttributes currentRequestAttributes() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes;
        }
        LOGGER.warn("[MCP-INVOKE-LOG] 无法获取当前 HTTP 请求上下文，三级 ID 留空");
        return null;
    }

    /** 从方法入参提取 sessionId：POJO 反射 getSessionId()，Map 取 "sessionId" key。 */
    private static String extractSessionId(Object[] args) {
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            if (arg == null || arg instanceof ServletRequest || arg instanceof ServletResponse) {
                continue;
            }
            String value = null;
            if (arg instanceof java.util.Map<?, ?> map) {
                Object raw = map.get("sessionId");
                value = raw == null ? null : String.valueOf(raw);
            } else {
                try {
                    value = (String) arg.getClass().getMethod("getSessionId").invoke(arg);
                } catch (Exception ignored) {
                    // 参数无 getSessionId 方法，跳过尝试下一个参数
                }
            }
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    /** 读取请求头；非 Web 线程返回 null。 */
    private static String headerValue(ServletRequestAttributes attributes, String headerName) {
        if (attributes == null) {
            return null;
        }
        return attributes.getRequest().getHeader(headerName);
    }

    /** 方法名记 类简名#方法名（如 BdSearchController#search）。 */
    private static String methodSignatureOf(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return signature.getDeclaringType().getSimpleName() + "#" + signature.getName();
    }

    /**
     * 入参序列化：逐项过滤 Servlet API 类型（HttpServletResponse 等不可序列化且无业务含义），
     * 其余参数合并为对象数组输出；无业务参数时记 "{}"。
     */
    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return "{}";
        }
        Object[] businessArgs =
                java.util.Arrays.stream(args)
                        .filter(arg -> !(arg instanceof ServletRequest) && !(arg instanceof ServletResponse))
                        .toArray();
        if (businessArgs.length == 0) {
            return "{}";
        }
        return serializeBody(businessArgs.length == 1 ? businessArgs[0] : businessArgs);
    }

    /** 整体序列化：null 记 "null"；序列化异常降级为 String.valueOf 并记 warn；超长截断。 */
    private String serializeBody(Object value) {
        if (value == null) {
            return "null";
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            LOGGER.warn("[MCP-INVOKE-LOG] 序列化报文失败，降级为 toString: {}", e.getMessage());
            json = String.valueOf(value);
        }
        return truncate(json, BODY_MAX_LEN);
    }

    /** 按字段容量截断持久化文本。 */
    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...[truncated]";
    }
}
