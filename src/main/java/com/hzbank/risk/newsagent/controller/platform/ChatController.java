package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.config.AgentProperties;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationTaskBoardView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.CreateConversationRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.MobileWorkspaceFileView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.RenameConversationRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.TaskArtifactView;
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
import com.hzbank.risk.newsagent.service.platform.SupervisorChatService;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.util.LlmSessionContext;
import com.hzbank.risk.newsagent.util.ResultObject;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import lombok.extern.slf4j.Slf4j;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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

    /** GET /{id} 白名单：仅保留关键 CoT 文本（Thinking/Text）与极轻量工具起止状态，剔除工具入参/出参大载荷。 */
    private static final Set<String> SLIM_EVENT_TYPES =
            Set.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA", "TOOL_CALL_START", "TOOL_RESULT_END");

    /** Mobile 端白名单：events 仅保留关键推理文本。 */
    private static final Set<String> MOBILE_EVENT_TYPES =
            Set.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA");

    /** 移动端工作区文件 Base64 预览允许的最大字节数（20MB）。 */
    private static final long MAX_MOBILE_PREVIEW_BYTES = 20L * 1024 * 1024;

    /** 移动端文本类文件直接解码附带 textContent 的最大字节数（2MB）。 */
    private static final long MAX_MOBILE_TEXT_BYTES = 2L * 1024 * 1024;

    /** 移动端文本预览最大字符数（超出后截断并提示）。 */
    private static final int MAX_MOBILE_TEXT_CHARS = 150_000;

    /** 移动端直接附带 UTF-8 文本内容的扩展名集合。 */
    private static final Set<String> MOBILE_TEXT_EXTENSIONS =
            Set.of(".md", ".txt", ".json", ".csv", ".log", ".xml", ".yaml", ".yml");

    private final ChatService chatService;

    private final ObjectMapper mapper;

    private final OperBaseInfo operBaseInfo;

    private final ConversationContextFactory contextFactory;

    private final IntentRecognitionService intentRecognitionService;

    private final AgentProperties agentProperties;

    private final AgentRoutingService agentRoutingService;

    private final IntentRecognitionLogRepository intentRecognitionLogRepository;

    private final ImageParseService imageParseService;

    private final SupervisorProperties supervisorProperties;

    private final SupervisorChatService supervisorChatService;

    private final SupervisorWorkspaceService supervisorWorkspaceService;

    @Autowired
    @Qualifier("chatRuntimeExecutor")
    private TaskExecutor chatRuntimeExecutor;

    /** 创建新对话会话。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView createConversation(@Valid @RequestBody CreateConversationRequest request) {
        return chatService.createConversation(request.modelName());
    }

    /** 查询当前操作员的对话会话列表（支持归档筛选与标题关键词搜索，严格按修改时间降序）。 */
    @GetMapping
    public ResultObject<List<ConversationView>> listConversations(
            @RequestParam(defaultValue = "false") boolean archived,
            @RequestParam(required = false) String keyword) {
        log.debug("开始查询会话列表 archived={} keyword={}", archived, keyword);
        List<ConversationView> list = chatService.listConversations(archived, keyword);
        return ResultObject.success(list);
    }

    /** 归档指定对话会话（移入已归档并清除未读提醒）。 */
    @PostMapping("/{id}/archive")
    public ResultObject<ConversationView> archiveConversation(@PathVariable String id) {
        log.info("归档会话, id={}", id);
        return ResultObject.success(chatService.archiveConversation(id, operBaseInfo.getOperNo()));
    }

    /** 取消归档指定对话会话（还原至正常会话列表）。 */
    @PostMapping("/{id}/unarchive")
    public ResultObject<ConversationView> unarchiveConversation(@PathVariable String id) {
        log.info("取消归档会话, id={}", id);
        return ResultObject.success(chatService.unarchiveConversation(id, operBaseInfo.getOperNo()));
    }

    /** 重命名指定对话会话标题。 */
    @PostMapping("/{id}/rename")
    public ResultObject<ConversationView> renameConversation(
            @PathVariable String id, @Valid @RequestBody RenameConversationRequest request) {
        log.info("重命名会话, id={}, title={}", id, request.title());
        return ResultObject.success(
                chatService.renameConversation(id, operBaseInfo.getOperNo(), request.title()));
    }

    /** 查询指定对话详情（events 仅保留 PC 端白名单事件类型）。 */
    @GetMapping("/{id}")
    public ConversationView getConversationDetail(@PathVariable String id) {
        log.info("开始查询会话详情, id={}", id);
        String operNo = operBaseInfo.getOperNo();
        ConversationView conversationView = chatService.getConversationDetail(id, operNo);
        return filterSessionEvents(conversationView, SLIM_EVENT_TYPES);
    }

    /** 查询移动端对话详情，返回完整的思考与正文文本块。 */
    @GetMapping("/mobile/{id}")
    public ConversationView getMobileConversationDetail(@PathVariable String id) {
        log.info("开始查询移动端会话详情, id={}", id);
        String operNo = operBaseInfo.getOperNo();
        ConversationView conversationView = chatService.getConversationDetail(id, operNo);
        return filterSessionEvents(conversationView, MOBILE_EVENT_TYPES);
    }

    /**
     * 同步发送对话消息：主子架构启用且未显式 @ 指定子智能体时直达主智能体（Super-Agent）；
     * 显式指定 agentId 或关闭主子架构时走直连/兼容路由。
     */
    @PostMapping("/{id}/messages")
    public ConversationView sendMessage(
            @PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        log.info("收到同步消息请求, id={}, filePath={}", id, request.filePath());
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();

        ImagePreprocessOutcome imageOutcome = preprocessImageAttachment(id, request, operNo, nodeNo);
        ChatMessageRequest effectiveReq = imageOutcome.request();
        if (shouldRouteToSupervisor(effectiveReq)) {
            return supervisorChatService.handleSync(
                    id, effectiveReq, operNo, nodeNo, imageOutcome.aigcLogId());
        }
        RoutingOutcome routingOutcome =
                resolveTargetAgentRequest(id, effectiveReq, operNo, nodeNo, true);
        if (routingOutcome.followupShortCircuit()) {
            return chatService.getConversationDetail(id, operNo);
        }
        return chatService.sendMessage(id, routingOutcome.request(), imageOutcome.aigcLogId());
    }

    /** 统一停止当前会话中活跃的主智能体流式生成或子智能体任务。 */
    @PostMapping("/{id}/stop")
    public ConversationView stopConversation(@PathVariable String id) {
        log.info("收到停止会话请求, conversationId={}", id);
        if (supervisorChatService.stopSupervisorIfActive(id)) {
            return chatService.getConversationDetail(id, operBaseInfo.getOperNo());
        }
        return chatService.stopConversation(id);
    }

    /** 查询当前对话的 Claw 子任务实时看板（含运行/排队/待审计数、排队位次与关联产物）。 */
    @GetMapping("/{id}/tasks")
    public ConversationTaskBoardView listConversationTasks(@PathVariable String id) {
        return supervisorChatService.getConversationTaskBoard(id, operBaseInfo.getOperNo());
    }

    /** 取消或停止当前对话中的指定子任务并释放并发槽位。 */
    @PostMapping("/{id}/tasks/{sessionId}/cancel")
    public ConversationTaskBoardView cancelConversationTask(
            @PathVariable String id,
            @PathVariable String sessionId,
            @RequestParam(required = false) String reason) {
        return supervisorChatService.cancelConversationTask(
                id, sessionId, operBaseInfo.getOperNo(), reason);
    }

    /** 查询当前对话下的全部受控归档产物（含子任务 PDF/TXT 与主智能体撰写的 Markdown 文档）。 */
    @GetMapping("/{id}/artifacts")
    public List<TaskArtifactView> listConversationArtifacts(@PathVariable String id) {
        return supervisorChatService.listConversationArtifacts(id, operBaseInfo.getOperNo());
    }

    /** 下载或在线预览指定对话的归档产物（带操作员与对话归属校验）。 */
    @GetMapping("/{id}/artifacts/{artifactId}/download")
    public ResponseEntity<Resource> downloadConversationArtifact(
            @PathVariable String id,
            @PathVariable String artifactId,
            @RequestParam(defaultValue = "false") boolean inline) {
        var resolved =
                supervisorWorkspaceService
                        .resolveArtifactForDownload(artifactId, id, operBaseInfo.getOperNo())
                        .orElseThrow(
                                () ->
                                        new com.hzbank.risk.newsagent.common.platform.exception
                                                .ResourceNotFoundException("归档产物不存在或无权访问"));
        return buildFileStreamResponse(
                resolved.physicalPath(),
                resolved.artifact().getFileName(),
                resolved.artifact().getMediaType(),
                inline);
    }

    /** 列出当前对话工作区下的全部可预览产物（统一合并 NAS 任务 output/ 目录、supervisor/ 目录与归档产物）。 */
    @GetMapping("/{id}/workspace/files")
    public List<SupervisorWorkspaceService.WorkspaceFileItem> listConversationWorkspaceFiles(
            @PathVariable String id) {
        String operNo = operBaseInfo.getOperNo();
        // 通过对话详情校验归属防越权
        chatService.getConversationDetail(id, operNo);
        return supervisorWorkspaceService.listUnifiedWorkspaceFiles(operNo, id);
    }

    /** 在线预览或下载工作区受控路径文件（支持 tasks/{sessionId}/output/*、supervisor/*、artifact:*）。 */
    @GetMapping("/{id}/workspace/file")
    public ResponseEntity<Resource> streamConversationWorkspaceFile(
            @PathVariable String id,
            @RequestParam String target,
            @RequestParam(defaultValue = "true") boolean inline) {
        String operNo = operBaseInfo.getOperNo();
        chatService.getConversationDetail(id, operNo);
        var resolved =
                supervisorWorkspaceService
                        .resolveWorkspaceFileForStream(operNo, id, target)
                        .orElseThrow(
                                () ->
                                        new com.hzbank.risk.newsagent.common.platform.exception
                                                .ResourceNotFoundException("工作区文件不存在或无权访问"));
        return buildFileStreamResponse(
                resolved.physicalPath(), resolved.fileName(), resolved.mediaType(), inline);
    }

    /** 移动端在线预览工作区受控路径文件：统一以 JSON + Base64（文本类同步附带 UTF-8 内容）返回。 */
    @GetMapping("/{id}/workspace/file/mobile")
    public MobileWorkspaceFileView previewMobileWorkspaceFile(
            @PathVariable String id, @RequestParam String target) {
        String operNo = operBaseInfo.getOperNo();
        chatService.getConversationDetail(id, operNo);
        var resolved =
                supervisorWorkspaceService
                        .resolveWorkspaceFileForStream(operNo, id, target)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("工作区文件不存在或无权访问"));
        try {
            long sizeBytes = Files.size(resolved.physicalPath());
            if (sizeBytes > MAX_MOBILE_PREVIEW_BYTES) {
                throw new ApiRequestException(
                        HttpStatus.PAYLOAD_TOO_LARGE, "文件超过移动端预览大小限制（20MB）");
            }
            byte[] bytes = Files.readAllBytes(resolved.physicalPath());
            String mediaType =
                    StringUtils.isNotBlank(resolved.mediaType())
                            ? resolved.mediaType()
                            : MediaType.APPLICATION_OCTET_STREAM_VALUE;
            String base64 = Base64.getEncoder().encodeToString(bytes);
            String dataUrl = "data:" + mediaType + ";base64," + base64;
            String textContent = resolveMobileTextContent(resolved.fileName(), mediaType, bytes);
            return new MobileWorkspaceFileView(
                    target,
                    resolved.fileName(),
                    mediaType,
                    bytes.length,
                    base64,
                    dataUrl,
                    textContent);
        } catch (IOException e) {
            log.error("移动端读取工作区文件失败, conversationId={}, target={}", id, target, e);
            throw new ApiRequestException(HttpStatus.INTERNAL_SERVER_ERROR, "读取工作区文件失败");
        }
    }

    /** 若为文本类产物且体积在安全上限内，同步解码 UTF-8 内容供移动端直接渲染。 */
    private String resolveMobileTextContent(String fileName, String mediaType, byte[] bytes) {
        if (bytes.length > MAX_MOBILE_TEXT_BYTES) {
            return null;
        }
        String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String lowerType = mediaType == null ? "" : mediaType.toLowerCase(Locale.ROOT);
        boolean isTextExt = MOBILE_TEXT_EXTENSIONS.stream().anyMatch(lowerName::endsWith);
        boolean isTextMime =
                lowerType.startsWith("text/")
                        || lowerType.contains("json")
                        || lowerType.contains("markdown");
        if (!isTextExt && !isTextMime) {
            return null;
        }
        String decoded = new String(bytes, StandardCharsets.UTF_8);
        if (decoded.length() > MAX_MOBILE_TEXT_CHARS) {
            return decoded.substring(0, MAX_MOBILE_TEXT_CHARS)
                    + "\n\n...（文件内容较长，仅展示前 15 万字）";
        }
        return decoded;
    }

    private ResponseEntity<Resource> buildFileStreamResponse(
            java.nio.file.Path physicalPath, String fileName, String rawMediaType, boolean inline) {
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            if (rawMediaType != null && !rawMediaType.isBlank()) {
                mediaType = MediaType.parseMediaType(rawMediaType);
                if ("text".equals(mediaType.getType()) && mediaType.getCharset() == null) {
                    mediaType = new MediaType(mediaType.getType(), mediaType.getSubtype(), StandardCharsets.UTF_8);
                }
            }
        } catch (Exception ignored) {
            // 保留默认二进制类型
        }
        ContentDisposition disposition =
                (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                        .filename(fileName, StandardCharsets.UTF_8)
                        .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(physicalPath));
    }

    /** 判断本轮消息是否应直达主智能体（Super-Agent 模式开启且前端未显式指定 @agentId）。 */
    private boolean shouldRouteToSupervisor(ChatMessageRequest request) {
        return supervisorProperties.isEnabled()
                && (request.agentId() == null || request.agentId().isBlank());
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
        // 显式放宽 SSE 异步超时至 10 分钟（Tomcat 默认仅 30 秒，会导致思考模型与多轮工具调用超时断连）
        asyncContext.setTimeout(600_000L);
        AtomicBoolean asyncCompleted = new AtomicBoolean(false);
        AtomicBoolean connected = new AtomicBoolean(true);
        asyncContext.addListener(
                new AsyncListener() {
                    @Override
                    public void onComplete(AsyncEvent event) {
                        connected.set(false);
                        asyncCompleted.set(true);
                    }

                    @Override
                    public void onTimeout(AsyncEvent event) {
                        log.warn("SSE 流式连接达到异步超时上限, conversationId={}", id);
                        connected.set(false);
                        completeAsyncContext(asyncContext, asyncCompleted);
                    }

                    @Override
                    public void onError(AsyncEvent event) {
                        log.debug("SSE 异步上下文发生错误, conversationId={}", id);
                        connected.set(false);
                        completeAsyncContext(asyncContext, asyncCompleted);
                    }

                    @Override
                    public void onStartAsync(AsyncEvent event) {}
                });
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

                        if (shouldRouteToSupervisor(baseRequestDto)) {
                            SupervisorChatService.PreparedSupervisorTurn turn =
                                    supervisorChatService.prepareSupervisorTurn(
                                            id, baseRequestDto, operNo, nodeNo, finalAigcLogId);
                            emitSseEvent(
                                    writer,
                                    connected,
                                    "accepted",
                                    filterSessionEvents(
                                            supervisorChatService.loadInitialConversation(turn),
                                            SLIM_EVENT_TYPES));
                            try {
                                ConversationView result =
                                        supervisorChatService.executeSupervisorTurn(
                                                turn,
                                                (eventType, payload) ->
                                                        emitSseEvent(
                                                                writer, connected, eventType, payload));
                                emitSseEvent(
                                        writer,
                                        connected,
                                        "complete",
                                        filterSessionEvents(result, SLIM_EVENT_TYPES));
                            } catch (RuntimeException exception) {
                                log.error("主智能体流式对话生成异常, conversationId={}", id, exception);
                                emitSseEvent(
                                        writer,
                                        connected,
                                        "error",
                                        Map.of("message", "主智能体生成请求异常，请刷新对话查看已保存的消息。"));
                                completeAsyncContext(asyncContext, asyncCompleted);
                            } finally {
                                if (!asyncCompleted.get()) {
                                    completeAsyncContext(asyncContext, asyncCompleted);
                                }
                            }
                            return;
                        }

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
            AgentSessionView t = filterSingleSessionEvents(m.task(), allowedTypes);
            List<AgentSessionView> filteredTasks =
                    m.tasks() == null
                            ? List.of()
                            : m.tasks().stream()
                                    .map(item -> filterSingleSessionEvents(item, allowedTypes))
                                    .toList();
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
                            filteredTasks,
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
                view.recentWeek(),
                view.archived(),
                view.archivedAtStr(),
                view.hasUnreadResult(),
                view.runningTaskCount(),
                view.queuedTaskCount(),
                view.waitingHumanCount());
    }

    /** 按端过滤子任务事件，并合并同一文本块的增量。 */
    private AgentSessionView filterSingleSessionEvents(
            AgentSessionView t, Set<String> allowedTypes) {
        if (t == null || t.events() == null) {
            return t;
        }
        List<RunEventView> compacted = compactKeyEvents(t, allowedTypes);
        return new AgentSessionView(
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
                compacted,
                t.modelName());
    }

    /** 按首次出现顺序返回白名单事件，同一文本块的片段按原顺序完整拼接。 */
    private List<RunEventView> compactKeyEvents(AgentSessionView session, Set<String> allowedTypes) {
        Map<String, StringBuilder> mergedTextMap = new java.util.LinkedHashMap<>();
        Map<String, RunEventView> textAnchorMap = new java.util.LinkedHashMap<>();
        List<Object> timelineTokens = new ArrayList<>();

        for (RunEventView e : session.events()) {
            if (e == null || !allowedTypes.contains(e.eventType())) {
                continue;
            }
            if ("TEXT_BLOCK_DELTA".equals(e.eventType()) || "THINKING_BLOCK_DELTA".equals(e.eventType())) {
                var json = e.payloadJson();
                String text = json != null && json.has("text") ? json.get("text").asText("") : "";
                if (text.isEmpty()) {
                    continue;
                }
                String replyId = json != null && json.has("reply_id") ? json.get("reply_id").asText("") : "";
                String blockId = json != null && json.has("block_id") ? json.get("block_id").asText("") : "";
                String key = e.eventType() + ":" + (e.runId() == null ? "" : e.runId()) + ":" + replyId + ":" + blockId;
                if (!mergedTextMap.containsKey(key)) {
                    mergedTextMap.put(key, new StringBuilder());
                    textAnchorMap.put(key, e);
                    timelineTokens.add(key);
                }
                mergedTextMap.get(key).append(text);
            } else {
                timelineTokens.add(e);
            }
        }

        List<RunEventView> normalized = new ArrayList<>();
        for (Object token : timelineTokens) {
            if (token instanceof RunEventView evt) {
                normalized.add(evt);
                continue;
            }
            String key = (String) token;
            String text = mergedTextMap.get(key).toString();
            RunEventView anchor = textAnchorMap.get(key);
            var payload = mapper.createObjectNode();
            if (anchor.payloadJson() != null) {
                if (anchor.payloadJson().has("reply_id")) {
                    payload.set("reply_id", anchor.payloadJson().get("reply_id"));
                }
                if (anchor.payloadJson().has("block_id")) {
                    payload.set("block_id", anchor.payloadJson().get("block_id"));
                }
            }
            payload.put("text", text);
            normalized.add(
                    new RunEventView(
                            anchor.id(),
                            anchor.runId(),
                            anchor.sequenceNo(),
                            anchor.eventType(),
                            payload,
                            anchor.createdAt(),
                            anchor.createdAtStr()));
        }

        return normalized;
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
