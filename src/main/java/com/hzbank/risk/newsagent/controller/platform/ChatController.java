package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.AgentProperties;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.CreateConversationRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.entity.externalCall.RecognizeResult;
import com.hzbank.risk.newsagent.entity.platform.IntentRecognitionLogEntity;
import com.hzbank.risk.newsagent.repository.platform.IntentRecognitionLogRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.service.platform.AgentRoutingService;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import com.hzbank.risk.newsagent.service.platform.ConversationContext;
import com.hzbank.risk.newsagent.service.platform.ConversationContextFactory;
import com.hzbank.risk.newsagent.service.platform.IntentRecognitionService;
import com.hzbank.risk.newsagent.util.LlmSessionContext;
import com.hzbank.risk.newsagent.util.ResultObject;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import lombok.extern.slf4j.Slf4j;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 会话与消息控制器：统一管理会话创建、查询、消息发送（同步/SSE 流式）及任务停止。
 */
@RestController
@RequestMapping("/api/v1/conversations")
@lombok.RequiredArgsConstructor
@Slf4j
public class ChatController {

    /** GET /{id} 白名单：events 中允许返回的 eventType。 */
    private static final Set<String> SLIM_EVENT_TYPES =
            Set.of(
                    "TEXT_BLOCK_DELTA",
                    "TOOL_CALL_START",
                    "TOOL_CALL_DELTA",
                    "TOOL_RESULT_TEXT_DELTA",
                    "TOOL_RESULT_DATA_DELTA",
                    "TOOL_RESULT_END");

    /** Mobile 端白名单：events 仅保留 TEXT_BLOCK_DELTA。 */
    private static final Set<String> MOBILE_EVENT_TYPES = Set.of("TEXT_BLOCK_DELTA");

    private final ChatService chatService;

    private final ObjectMapper mapper;

    private final OperBaseInfo operBaseInfo;

    private final ConversationContextFactory contextFactory;

    private final IntentRecognitionService intentRecognitionService;

    private final AgentProperties agentProperties;

    private final AgentRoutingService agentRoutingService;

    private final IntentRecognitionLogRepository intentRecognitionLogRepository;

    private final ImageParseService imageParseService;

    @Autowired
    @Qualifier("chatRuntimeExecutor")
    private TaskExecutor chatRuntimeExecutor;

    /** 创建新对话会话。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView createConversation(@Valid @RequestBody CreateConversationRequest request) {
        return chatService.createConversation(request.modelName());
    }

    /** 查询当前操作员的对话会话列表。 */
    @GetMapping
    public ResultObject<List<ConversationView>> listConversations() {
        log.info("开始查询会话列表");
        List<ConversationView> list = chatService.listConversations();
        log.info("会话列表查询完成，共 {} 条", list.size());
        return ResultObject.success(list);
    }

    /** 查询指定对话详情（events 仅保留 PC 端白名单事件类型）。 */
    @GetMapping("/{id}")
    public ConversationView getConversationDetail(@PathVariable String id) {
        log.info("开始查询会话详情, id={}", id);
        String operNo = operBaseInfo.getOperNo();
        ConversationView conversationView = chatService.getConversationDetail(id, operNo);
        return filterSessionEvents(conversationView, SLIM_EVENT_TYPES);
    }

    /** 查询移动端对话详情（events 仅保留 TEXT_BLOCK_DELTA 类型）。 */
    @GetMapping("/mobile/{id}")
    public ConversationView getMobileConversationDetail(@PathVariable String id) {
        log.info("开始查询移动端会话详情, id={}", id);
        String operNo = operBaseInfo.getOperNo();
        ConversationView conversationView = chatService.getConversationDetail(id, operNo);
        return filterSessionEvents(conversationView, MOBILE_EVENT_TYPES);
    }

    /**
     * 同步发送对话消息：前置执行图片识别与意图路由，统一交由目标智能体处理。
     */
    @PostMapping("/{id}/messages")
    public ConversationView sendMessage(
            @PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        log.info("收到同步消息请求, id={}, filePath={}", id, request.filePath());
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();

        ImagePreprocessOutcome imageOutcome = preprocessImageAttachment(id, request, operNo, nodeNo);
        RoutingOutcome routingOutcome =
                resolveTargetAgentRequest(id, imageOutcome.request(), operNo, nodeNo, true);
        if (routingOutcome.followupShortCircuit()) {
            return chatService.getConversationDetail(id, operNo);
        }
        return chatService.sendMessage(id, routingOutcome.request(), imageOutcome.aigcLogId());
    }

    /** 统一停止当前会话中运行中或等待人工审核的智能体任务。 */
    @PostMapping("/{id}/stop")
    public ConversationView stopConversation(@PathVariable String id) {
        log.info("收到停止会话请求, conversationId={}", id);
        return chatService.stopConversation(id);
    }

    /**
     * 【异步调用 | Servlet AsyncContext + 线程池: chatRuntimeExecutor】
     * 流式 SSE 发送对话消息：主线程捕获操作员上下文与图片识别结果后，交由 {@code chatRuntimeExecutor}
     * 异步执行意图路由、消息预占与 SSE 事件推送（accepted / complete / error）。
     */
    @PostMapping(value = "/{id}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public void streamMessage(
            HttpServletRequest request,
            ServletResponse response,
            @PathVariable String id,
            @Valid @RequestBody ChatMessageRequest requestDto) {
        log.info("收到流式消息请求, id={}, filePath={}", id, requestDto.filePath());
        AsyncContext asyncContext = request.startAsync();
        AtomicBoolean asyncCompleted = new AtomicBoolean(false);
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();

        ImagePreprocessOutcome imageOutcome = preprocessImageAttachment(id, requestDto, operNo, nodeNo);
        final ChatMessageRequest baseRequestDto = imageOutcome.request();
        final Long finalAigcLogId = imageOutcome.aigcLogId();

        chatRuntimeExecutor.execute(
                () -> {
                    try {
                        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
                        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                        PrintWriter writer = response.getWriter();
                        AtomicBoolean connected = new AtomicBoolean(true);

                        RoutingOutcome routingOutcome =
                                resolveTargetAgentRequest(id, baseRequestDto, operNo, nodeNo, false);

                        ChatService.PreparedTurn turn =
                                chatService.prepareMessageTurn(
                                        id, routingOutcome.request(), operNo, nodeNo, finalAigcLogId);
                        emitSseEvent(writer, connected, "accepted", chatService.loadInitialConversation(turn));

                        try {
                            ConversationView result =
                                    chatService.completeMessageTurn(
                                            turn,
                                            text ->
                                                    emitSseEvent(
                                                            writer,
                                                            connected,
                                                            "delta",
                                                            Map.of(
                                                                    "request_id",
                                                                    baseRequestDto.requestId(),
                                                                    "text",
                                                                    text)));
                            emitSseEvent(writer, connected, "complete", result);
                        } catch (RuntimeException exception) {
                            log.error("流式对话生成异常, conversationId={}", id, exception);
                            emitSseEvent(
                                    writer,
                                    connected,
                                    "error",
                                    Map.of("message", "生成请求异常，请刷新对话查看已保存的消息。"));
                            completeAsyncContext(asyncContext, asyncCompleted);
                        } finally {
                            if (!asyncCompleted.get()) {
                                completeAsyncContext(asyncContext, asyncCompleted);
                            }
                        }
                    } catch (Exception e) {
                        completeAsyncContext(asyncContext, asyncCompleted);
                        log.error("流式输出异步处理异常, conversationId={}", id, e);
                    }
                });
    }

    /**
     * 图片附件前置识别：filePath 非空时读取文件并调用图像识别，用识别文本替换 content 参与后续路由。
     */
    private ImagePreprocessOutcome preprocessImageAttachment(
            String conversationId, ChatMessageRequest request, String operNo, String nodeNo) {
        if (request.filePath() == null || request.filePath().isBlank()) {
            return new ImagePreprocessOutcome(request, null);
        }
        try {
            var file = chatService.loadLocalFile(request.filePath());
            RecognizeResult recognized =
                    imageParseService.recognizeWithLogId(
                            file.getBytes(),
                            file.getOriginalFilename(),
                            conversationId,
                            operNo,
                            nodeNo);
            ChatMessageRequest effectiveRequest = request;
            if (recognized.getResult() != null && !recognized.getResult().isBlank()) {
                effectiveRequest =
                        new ChatMessageRequest(
                                request.requestId(),
                                recognized.getResult(),
                                request.agentId(),
                                request.modelName(),
                                request.webSearchEnabled(),
                                request.filePath());
                log.info("图片识别成功，content 已替换为识别结果, aigcLogId={}", recognized.getLogId());
            } else {
                log.warn("图片识别结果为空，保留原始 content");
            }
            return new ImagePreprocessOutcome(effectiveRequest, recognized.getLogId());
        } catch (Exception e) {
            log.warn("图片识别失败，保留原始 content: {}", e.getMessage());
            return new ImagePreprocessOutcome(request, null);
        }
    }

    /**
     * 统一解析目标智能体：优先尊重前端显式指定的 agentId，其次执行意图识别路由，
     * 最终按配置项 {@code agent.default-fallback-intent} 兜底到平台级智能体（不再落入普通 LLM 对话）。
     */
    private RoutingOutcome resolveTargetAgentRequest(
            String conversationId,
            ChatMessageRequest baseRequest,
            String operNo,
            String nodeNo,
            boolean allowFollowupShortCircuit) {
        String effectiveAgentId = baseRequest.agentId();
        boolean hasUserSpecifiedAgent = effectiveAgentId != null && !effectiveAgentId.isBlank();

        if (!hasUserSpecifiedAgent && agentProperties.isIntentRecognitionEnabled()) {
            ConversationContext context = contextFactory.loadContext(conversationId);
            LlmSessionContext.set(conversationId);
            IntentRecognitionService.IntentResult intent;
            try {
                intent = intentRecognitionService.recognizeIntent(baseRequest.content(), context);
            } finally {
                LlmSessionContext.clear();
            }
            log.info(
                    "意图识别结果: conversationId={}, intent={}, confidence={}, reason={}",
                    conversationId,
                    intent.intent(),
                    intent.confidence(),
                    intent.reason());

            IntentRecognitionLogEntity logEntity =
                    saveIntentRecognitionLogSafely(
                            conversationId, baseRequest, context, intent, operNo, nodeNo);

            if (allowFollowupShortCircuit
                    && IntentRecognitionService.IntentType.FOLLOWUP_QUERY == intent.intent()
                    && context.hasFollowupableTask()) {
                log.info("命中跟进查询短路，直接返回会话视图, conversationId={}", conversationId);
                updateIntentLogExecutionStatusSafely(logEntity, "success", null);
                return new RoutingOutcome(baseRequest, true);
            }

            String routedAgentId =
                    agentRoutingService.getAgentByIntent(intent.intent().name()).orElse(null);
            if (routedAgentId != null && !routedAgentId.isBlank()) {
                log.info("按意图 '{}' 路由到智能体: {}", intent.intent(), routedAgentId);
                effectiveAgentId = routedAgentId;
                updateIntentLogExecutionStatusSafely(logEntity, null, routedAgentId);
            }
        }

        // 未命中具体业务智能体时，按配置的默认兜底意图路由到平台级智能体
        if (StringUtils.isBlank(effectiveAgentId)) {
            String fallbackIntent = agentProperties.getDefaultFallbackIntent();
            if (StringUtils.isNotBlank(fallbackIntent)) {
                effectiveAgentId = agentRoutingService.getAgentByIntent(fallbackIntent).orElse(null);
            }
        }

        ChatMessageRequest finalRequest =
                Objects.equals(effectiveAgentId, baseRequest.agentId())
                        ? baseRequest
                        : new ChatMessageRequest(
                                baseRequest.requestId(),
                                baseRequest.content(),
                                effectiveAgentId,
                                baseRequest.modelName(),
                                false,
                                baseRequest.filePath());
        return new RoutingOutcome(finalRequest, false);
    }

    /** 留痕保存意图识别日志（异常降级不阻断主对话流程）。 */
    private IntentRecognitionLogEntity saveIntentRecognitionLogSafely(
            String conversationId,
            ChatMessageRequest request,
            ConversationContext context,
            IntentRecognitionService.IntentResult intent,
            String operNo,
            String nodeNo) {
        try {
            IntentRecognitionLogEntity logEntity = new IntentRecognitionLogEntity();
            logEntity.setConversationId(conversationId);
            logEntity.setRequestId(request.requestId());
            logEntity.setUserMessage(request.content());
            logEntity.setContextInfo(buildContextJson(context));
            logEntity.setHasActiveTask(context.hasActiveTask());
            logEntity.setIntentType(intent.intent().name());
            logEntity.setConfidence(intent.confidence());
            logEntity.setReason(intent.reason());
            logEntity.setModelName(agentProperties.getDefaultModelName());
            logEntity.setIsUserSpecified(false);
            logEntity.setOperNo(operNo);
            logEntity.setNodeNo(nodeNo);
            intentRecognitionLogRepository.save(logEntity);
            return logEntity;
        } catch (Exception e) {
            log.error("保存意图识别日志失败: {}", e.toString(), e);
            return null;
        }
    }

    /** 更新意图识别日志的路由结果或执行状态（异常降级不阻断主流程）。 */
    private void updateIntentLogExecutionStatusSafely(
            IntentRecognitionLogEntity logEntity, String executionStatus, String routedAgentId) {
        if (logEntity == null) {
            return;
        }
        try {
            if (executionStatus != null) {
                logEntity.setExecutionStatus(executionStatus);
            }
            if (routedAgentId != null) {
                logEntity.setRoutedAgentId(routedAgentId);
            }
            intentRecognitionLogRepository.update(logEntity);
        } catch (Exception e) {
            log.error("更新意图识别日志失败: {}", e.toString(), e);
        }
    }

    /** 向 SSE 响应流写入单条事件；客户端断开时静默标记断开而不影响后端任务持久化。 */
    private void emitSseEvent(PrintWriter writer, AtomicBoolean connected, String type, Object data) {
        synchronized (writer) {
            if (!connected.get()) {
                return;
            }
            try {
                String event =
                        "event: " + type + "\ndata: " + mapper.writeValueAsString(data) + "\n\n";
                writer.write(event);
                writer.flush();
            } catch (IOException | IllegalStateException | NullPointerException exception) {
                log.debug("客户端已断开 SSE 连接: {}", exception.getClass().getSimpleName());
                connected.set(false);
            }
        }
    }

    /** 安全关闭 Servlet AsyncContext，避免重复调用 complete 抛出 IllegalStateException。 */
    private void completeAsyncContext(AsyncContext asyncContext, AtomicBoolean asyncCompleted) {
        if (!asyncCompleted.get()) {
            synchronized (asyncCompleted) {
                if (!asyncCompleted.get()) {
                    try {
                        asyncContext.complete();
                        asyncCompleted.set(true);
                    } catch (IllegalStateException e) {
                        log.debug("AsyncContext 已关闭: {}", e.getMessage());
                        asyncCompleted.set(true);
                    }
                }
            }
        }
    }

    /** 过滤任务事件列表，仅保留白名单内的 eventType，其余消息与阶段产物原样返回。 */
    private ConversationView filterSessionEvents(ConversationView view, Set<String> allowedTypes) {
        if (view == null || view.messages() == null) {
            return view;
        }
        List<ChatMessageView> slimmerMessages = new ArrayList<>(view.messages().size());
        for (ChatMessageView m : view.messages()) {
            AgentSessionView t = m.task();
            if (t != null && t.events() != null) {
                List<RunEventView> filteredEvents =
                        t.events().stream()
                                .filter(e -> e != null && allowedTypes.contains(e.eventType()))
                                .toList();
                t =
                        new AgentSessionView(
                                t.id(),
                                t.agentId(),
                                t.title(),
                                t.status(),
                                t.currentStage(),
                                t.inputText(),
                                t.outputText(),
                                t.startedAt(),
                                t.startedAtStr(),
                                t.finishedAt(),
                                t.finishedAtStr(),
                                t.createdAt(),
                                t.createdAtStr(),
                                t.updatedAt(),
                                t.updatedAtStr(),
                                t.lastRunError(),
                                t.pendingInteraction(),
                                t.messages(),
                                t.stageResults(),
                                filteredEvents,
                                t.modelName());
            }
            slimmerMessages.add(
                    new ChatMessageView(
                            m.id(),
                            m.sequenceNo(),
                            m.role(),
                            m.content(),
                            m.requestId(),
                            m.agentId(),
                            m.taskSessionId(),
                            m.modelName(),
                            m.status(),
                            m.errorMessage(),
                            m.createdAt(),
                            m.createdAtStr(),
                            t,
                            m.filePath()));
        }
        return new ConversationView(
                view.id(),
                view.title(),
                view.modelName(),
                view.status(),
                view.createdAt(),
                view.updatedAt(),
                view.createdAtStr(),
                view.updatedAtStr(),
                slimmerMessages,
                view.readStatus(),
                view.recentWeek());
    }

    /** 序列化会话上下文状态供意图识别日志留痕。 */
    private String buildContextJson(ConversationContext context) {
        if (context == null) {
            return null;
        }
        try {
            Map<String, Object> contextMap = new HashMap<>();
            contextMap.put("hasActiveTask", context.hasActiveTask());
            contextMap.put("hasCompletedTask", context.hasCompletedTask());
            contextMap.put("hasFollowupableTask", context.hasFollowupableTask());
            contextMap.put(
                    "lastTaskStatus",
                    context.getLastTaskStatus() != null ? context.getLastTaskStatus() : "null");
            return mapper.writeValueAsString(contextMap);
        } catch (Exception e) {
            log.warn("构建上下文 JSON 失败: {}", e.getMessage());
            return null;
        }
    }

    private record ImagePreprocessOutcome(ChatMessageRequest request, Long aigcLogId) {}

    private record RoutingOutcome(ChatMessageRequest request, boolean followupShortCircuit) {}
}
