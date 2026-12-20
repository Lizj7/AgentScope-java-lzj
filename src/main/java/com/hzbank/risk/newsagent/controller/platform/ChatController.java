package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;

import com.hzbank.risk.newsagent.util.LogSupport;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.task.TaskExecutor;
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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.AgentProperties;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationTaskBoardView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.CreateConversationRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.RenameConversationRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.TaskArtifactView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.entity.externalCall.RecognizeResult;
import com.hzbank.risk.newsagent.entity.platform.IntentRecognitionLogEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.repository.platform.IntentRecognitionLogRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.service.platform.AgentRoutingService;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import com.hzbank.risk.newsagent.service.platform.ConversationContext;
import com.hzbank.risk.newsagent.service.platform.ConversationContextFactory;
import com.hzbank.risk.newsagent.service.platform.IntentRecognitionService;
import com.hzbank.risk.newsagent.service.platform.SupervisorChatService;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService;
import com.hzbank.risk.newsagent.util.LlmSessionContext;
import com.hzbank.risk.newsagent.util.ResultObject;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

/**
 * 会话与消息控制器：统一管理会话创建、查询、消息发送（同步/SSE 流式）及任务停止。
 */
@RestController
@RequestMapping("/api/v1/conversations")
@lombok.RequiredArgsConstructor
@Slf4j
public class ChatController {

    /** GET /{id} 白名单：保留关键 CoT 文本、轻量工具起止与异步外部服务进度事件，剔除工具入参/出参大载荷。 */
    private static final Set<String> SLIM_EVENT_TYPES = Set.of(
            "THINKING_BLOCK_DELTA",
            "TEXT_BLOCK_DELTA",
            "TOOL_CALL_START",
            "TOOL_RESULT_END",
            "ASYNC_SERVICE_DISPATCHED",
            "ASYNC_SERVICE_PROGRESS",
            "ASYNC_SERVICE_COMPLETED",
            "ASYNC_SERVICE_FAILED");

    /** Mobile 端白名单：events 仅保留关键推理文本。 */
    private static final Set<String> MOBILE_EVENT_TYPES =
            Set.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA");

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

    private final JngChatConversationMapper chatConversationMapper;

    private final WorkflowIntakeGateService workflowIntakeGateService;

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
        log.debug("开始查询会话列表 archived={} hasKeyword={}", archived, keyword != null);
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
        log.info("重命名会话, id={}", id);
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
        long start = System.nanoTime();
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();
        // 在 web 请求线程上提前提取 token，避免异步线程访问 @RequestScope OperBaseInfo bean
        final String currentToken = operBaseInfo.getToken();

        log.info("[对话受理] 收到同步请求 operNo={} nodeNo={} modelName={} contentLen={} hasAttachment={}",
                operNo, nodeNo, LogSupport.summary(request.modelName()),
                request.content() == null ? 0 : request.content().length(),
                request.filePath() != null && !request.filePath().isBlank());
        try (RuntimeConfigurationRepository.OrchestratorProfileScope ignored =
                RuntimeConfigurationRepository.openOrchestratorProfileScope()) {
            ImagePreprocessOutcome imageOutcome = preprocessImageAttachment(id, request, operNo, nodeNo);
            ChatMessageRequest effectiveReq = imageOutcome.request();
            if (shouldRouteToSupervisor(effectiveReq)) {
                log.info("同步消息路由至主智能体(Super-Agent), conversationId={}, requestId={}, aigcLogId={}",
                        id, effectiveReq.requestId(), imageOutcome.aigcLogId());
                return supervisorChatService.handleSync(
                        id, effectiveReq, operNo, nodeNo, currentToken, imageOutcome.aigcLogId());
            }
            WorkflowIntakeGateService.IntakeDecision intakeDecision =
                    evaluateExplicitAgentIntake(id, effectiveReq);
            if (intakeDecision != null && !intakeDecision.accepted()) {
                if (supervisorProperties != null && supervisorProperties.isEnabled()) {
                    log.info(
                            "[前置准入门禁] 拦截无关/寒暄输入，降级转交主智能体 targetAgent={} reason={} costMs={}",
                            LogSupport.summary(intakeDecision.targetAgentName()),
                            LogSupport.summary(intakeDecision.reason()),
                            intakeDecision.costMs());
                    return supervisorChatService.handleSync(
                            id,
                            withoutAgentId(effectiveReq),
                            operNo,
                            nodeNo,
                            currentToken,
                            imageOutcome.aigcLogId());
                }
                log.info(
                        "[前置准入门禁] 拦截无关/寒暄输入，直接返回礼貌引导 targetAgent={} reason={} costMs={}",
                        LogSupport.summary(intakeDecision.targetAgentName()),
                        LogSupport.summary(intakeDecision.reason()),
                        intakeDecision.costMs());
                return chatService.recordDirectReply(
                        id,
                        effectiveReq,
                        workflowIntakeGateService.buildGuidanceMessage(
                                intakeDecision.targetAgentName()),
                        operNo,
                        imageOutcome.aigcLogId());
            }
            log.info("同步消息走直连/意图路由分支, conversationId={}, requestId={}, agentId={}",
                    id, effectiveReq.requestId(), effectiveReq.agentId());
            RoutingOutcome routingOutcome =
                    resolveTargetAgentRequest(id, effectiveReq, operNo, nodeNo, true);
            if (routingOutcome.followupShortCircuit()) {
                log.info("同步消息命中跟进查询短路, 直接返回会话视图, conversationId={}, requestId={}",
                        id, effectiveReq.requestId());
                return chatService.getConversationDetail(id, operNo);
            }
            log.info("同步消息进入普通 LLM 对话处理, conversationId={}, requestId={}, agentId={}",
                    id, routingOutcome.request().requestId(), routingOutcome.request().agentId());
            return chatService.sendMessage(id, routingOutcome.request(), imageOutcome.aigcLogId());
        } catch (RuntimeException failure) {
            log.error("[对话受理] 同步请求异常 costMs={}", LogSupport.costMs(start), failure);
            throw failure;
        } finally {
            log.info("[对话受理] 同步请求结束 costMs={}", LogSupport.costMs(start));
        }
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
        log.info("[对话受理] 用户取消子任务 convId={} sessionId={} operNo={} reason={}",
                id, sessionId, operBaseInfo.getOperNo(), reason == null || reason.isBlank() ? "看板取消" : "用户指定");
        return supervisorChatService.cancelConversationTask(
                id, sessionId, operBaseInfo.getOperNo(), reason);
    }

    /** 查询当前对话下的全部受控归档产物（含子任务 PDF/TXT 与主智能体撰写的 Markdown 文档）。 */
    @GetMapping("/{id}/artifacts")
    public ResultObject<List<TaskArtifactView>> listConversationArtifacts(@PathVariable String id) {
        return ResultObject.success(
                supervisorChatService.listConversationArtifacts(id, operBaseInfo.getOperNo()));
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
    public ResultObject<List<SupervisorWorkspaceService.WorkspaceFileItem>>
            listConversationWorkspaceFiles(@PathVariable String id) {
        String operNo = operBaseInfo.getOperNo();
        // 通过对话详情校验归属防越权
        chatService.getConversationDetail(id, operNo);
        return ResultObject.success(supervisorWorkspaceService.listUnifiedWorkspaceFiles(operNo, id));
    }

    /**
     * 下载工作区受控路径文件（支持 tasks/{sessionId}/output/*、supervisor/*、artifact:*），仅下载不支持在线预览。
     * <p>
     * 不做登录态归属校验：operNo 从会话表 jng_chat_conversation.oper_no 按 conversationId 查询获取（与 docCenter/download 链路一致）；
     * 路径越狱拦截由 SupervisorWorkspaceService.resolveReadablePath 完成，文件不存在时返回 404。
     *
     * @param id     对话ID（conversationId）
     * @param target 工作区受控路径（NAS 相对路径）
     * @return 二进制文件流，Content-Disposition 恒为 attachment
     */
    @GetMapping("/{id}/workspace/file")
    public ResponseEntity<byte[]> downloadConversationWorkspaceFile(
            @PathVariable String id,
            @RequestParam String target) {
        log.info("[Workspace] workspaceFile 收到请求 conversationId={} target={}", id, LogSupport.summary(target));
        // 不做登录态归属校验，operNo 取会话发起人（jng_chat_conversation.oper_no），与 docCenter/download 取值方式一致
        String ownerOperNo = chatConversationMapper.findOperNoById(id);
        if (ownerOperNo == null || ownerOperNo.isBlank()) {
            throw new com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException(
                    "对话不存在或无权访问");
        }
        SupervisorWorkspaceService.WorkspaceFileDownload download =
                supervisorWorkspaceService.downloadFile(ownerOperNo, id, target);
        log.info("[Workspace] workspaceFile 处理完成 fileName={} size={} bytes",
                LogSupport.summary(download.fileName()), download.bytes().length);
        String safeName =
                (download.fileName() == null || download.fileName().isBlank())
                        ? "download"
                        : download.fileName();
        String rfc5987 = URLEncoder.encode(safeName, StandardCharsets.UTF_8).replace("+", "%20");
        String disposition = "attachment; filename=\"" + rfc5987 + "\"; filename*=UTF-8''" + rfc5987;
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(download.bytes());
    }

    // 移动端工作区文件预览接口已废弃：getPreviewInfo 已改为需要显式 sessionId 入参（POST + FilePreviewRequestDTO），
    // 本 GET 接口无 sessionId 来源，待后续按新签名改造后恢复。
    // @GetMapping("/{id}/workspace/file/mobile")
    // public ResultObject<String> previewMobileWorkspaceFile(
    //         @PathVariable String id,
    //         @RequestParam String target) {
    //     return ResultObject.success(docCenterService.getPreviewInfo(id, target));
    // }

    /** 按字符上限截断可空文本。 */
    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    /** 构造文件预览或下载响应，无法解析媒体类型时使用二进制类型。 */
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
        String safeName = (fileName == null || fileName.isBlank()) ? "download" : fileName;    
        String rfc5987 = URLEncoder.encode(safeName, StandardCharsets.UTF_8).replace("+", "%20");
        String disposition =
                (inline ? "inline" : "attachment")
                        + "; filename=\"" + rfc5987 + "\"; filename*=UTF-8''" + rfc5987;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(new FileSystemResource(physicalPath));
    }

    /** 判断本轮消息是否应直达主智能体（Super-Agent 模式开启且前端未显式指定 @agentId）。 */
    private boolean shouldRouteToSupervisor(ChatMessageRequest request) {
        return supervisorProperties != null
                && supervisorProperties.isEnabled()
                && !hasExplicitAgentId(request);
    }

    /** 判断请求是否显式指定了目标智能体。 */
    private static boolean hasExplicitAgentId(ChatMessageRequest request) {
        return request != null && request.agentId() != null && !request.agentId().isBlank();
    }

    /** 判断请求是否携带图片或文件附件。 */
    private static boolean hasAttachments(ChatMessageRequest request) {
        return request != null && request.filePath() != null && !request.filePath().isBlank();
    }

    /** 复制请求并移除 agentId，供入口前置门禁拦截后自动降级转交主智能体处理。 */
    private static ChatMessageRequest withoutAgentId(ChatMessageRequest request) {
        return new ChatMessageRequest(
                request.requestId(),
                request.content(),
                null,
                request.modelName(),
                request.webSearchEnabled(),
                request.filePath());
    }

    /** 对带显式 @agentId 的请求执行受控工作流入口前置轻量准入判定。 */
    private WorkflowIntakeGateService.IntakeDecision evaluateExplicitAgentIntake(
            String conversationId, ChatMessageRequest request) {
        if (workflowIntakeGateService == null || !hasExplicitAgentId(request)) {
            return null;
        }
        return workflowIntakeGateService.evaluate(
                request.agentId(), request.content(), hasAttachments(request), conversationId);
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
        long start = System.nanoTime();
        var requestContext = MdcUtils.getCopyOfContextMap();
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
                        try (MdcScope ignored = MdcScope.withSnapshot(requestContext)) {
                            log.warn("[对话受理] SSE 达到异步超时上限 sseConnected={} costMs={}",
                                    connected.get(), LogSupport.costMs(start));
                        }
                        connected.set(false);
                        completeAsyncContext(asyncContext, asyncCompleted);
                    }

                    @Override
                    public void onError(AsyncEvent event) {
                        try (MdcScope ignored = MdcScope.withSnapshot(requestContext)) {
                            log.warn("[对话受理] SSE 异步上下文发生错误 sseConnected={} costMs={}",
                                    connected.get(), LogSupport.costMs(start));
                        }
                        connected.set(false);
                        completeAsyncContext(asyncContext, asyncCompleted);
                    }

                    @Override
                    public void onStartAsync(AsyncEvent event) {}
                });
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();
        // 在 web 请求线程上提前提取 token，避免异步线程访问 @RequestScope OperBaseInfo bean
        final String currentToken = operBaseInfo.getToken();

        log.info("[对话受理] 收到流式请求 operNo={} nodeNo={} modelName={} contentLen={} hasAttachment={}",
                operNo, nodeNo, LogSupport.summary(requestDto.modelName()),
                requestDto.content() == null ? 0 : requestDto.content().length(),
                requestDto.filePath() != null && !requestDto.filePath().isBlank());
        ImagePreprocessOutcome imageOutcome = preprocessImageAttachment(id, requestDto, operNo, nodeNo);
        final ChatMessageRequest baseRequestDto = imageOutcome.request();
        final Long finalAigcLogId = imageOutcome.aigcLogId();

        chatRuntimeExecutor.execute(
                () -> {
                    try (RuntimeConfigurationRepository.OrchestratorProfileScope ignored =
                            RuntimeConfigurationRepository.openOrchestratorProfileScope()) {
                        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
                        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                        PrintWriter writer = response.getWriter();

                        if (shouldRouteToSupervisor(baseRequestDto)) {
                            log.info("流式消息路由至主智能体(Super-Agent), conversationId={}, requestId={}, aigcLogId={}",
                                    id, baseRequestDto.requestId(), finalAigcLogId);
                            streamWithSupervisor(
                                    writer,
                                    connected,
                                    asyncContext,
                                    asyncCompleted,
                                    start,
                                    id,
                                    baseRequestDto,
                                    operNo,
                                    nodeNo,
                                    currentToken,
                                    finalAigcLogId);
                            return;
                        }

                        WorkflowIntakeGateService.IntakeDecision intakeDecision =
                                evaluateExplicitAgentIntake(id, baseRequestDto);
                        if (intakeDecision != null && !intakeDecision.accepted()) {
                            if (supervisorProperties != null && supervisorProperties.isEnabled()) {
                                log.info(
                                        "[前置准入门禁] 拦截无关/寒暄输入，降级转交主智能体 targetAgent={} reason={} costMs={}",
                                        LogSupport.summary(intakeDecision.targetAgentName()),
                                        LogSupport.summary(intakeDecision.reason()),
                                        intakeDecision.costMs());
                                streamWithSupervisor(
                                        writer,
                                        connected,
                                        asyncContext,
                                        asyncCompleted,
                                        start,
                                        id,
                                        withoutAgentId(baseRequestDto),
                                        operNo,
                                        nodeNo,
                                        currentToken,
                                        finalAigcLogId);
                                return;
                            }
                            log.info(
                                    "[前置准入门禁] 拦截无关/寒暄输入，直接返回礼貌引导 targetAgent={} reason={} costMs={}",
                                    LogSupport.summary(intakeDecision.targetAgentName()),
                                    LogSupport.summary(intakeDecision.reason()),
                                    intakeDecision.costMs());
                            ConversationView guidanceView =
                                    filterSessionEvents(
                                            chatService.recordDirectReply(
                                                    id,
                                                    baseRequestDto,
                                                    workflowIntakeGateService.buildGuidanceMessage(
                                                            intakeDecision.targetAgentName()),
                                                    operNo,
                                                    finalAigcLogId),
                                            SLIM_EVENT_TYPES);
                            emitSseEvent(writer, connected, "accepted", guidanceView);
                            emitSseEvent(writer, connected, "complete", guidanceView);
                            completeAsyncContext(asyncContext, asyncCompleted);
                            return;
                        }

                        log.info("流式消息走直连/意图路由分支, conversationId={}, requestId={}, agentId={}",
                                id, baseRequestDto.requestId(), baseRequestDto.agentId());
                        RoutingOutcome routingOutcome =
                                resolveTargetAgentRequest(id, baseRequestDto, operNo, nodeNo, false);

                        log.info("流式消息进入普通 LLM 对话处理, conversationId={}, requestId={}, agentId={}",
                                id, routingOutcome.request().requestId(), routingOutcome.request().agentId());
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
                            log.info("[对话受理] 流式对话完成 sseConnected={} costMs={}",
                                    connected.get(), LogSupport.costMs(start));
                            emitSseEvent(writer, connected, "complete", result);
                        } catch (RuntimeException exception) {
                            log.error("[对话受理] 流式对话生成异常 sseConnected={} costMs={}",
                                    connected.get(), LogSupport.costMs(start), exception);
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
                        log.error("[对话受理] 流式输出异步处理异常 sseConnected={} costMs={}",
                                connected.get(), LogSupport.costMs(start), e);
                    }
                });
    }

    /** 走主智能体流式对话并推送标准 SSE 事件（accepted / delta / complete / error）。 */
    private void streamWithSupervisor(
            PrintWriter writer,
            AtomicBoolean connected,
            AsyncContext asyncContext,
            AtomicBoolean asyncCompleted,
            long start,
            String conversationId,
            ChatMessageRequest request,
            String operNo,
            String nodeNo,
            String currentToken,
            Long aigcLogId) {
        SupervisorChatService.PreparedSupervisorTurn turn =
                supervisorChatService.prepareSupervisorTurn(
                        conversationId, request, operNo, nodeNo, currentToken, aigcLogId);
        emitSseEvent(
                writer,
                connected,
                "accepted",
                filterSessionEvents(
                        supervisorChatService.loadInitialConversation(turn), SLIM_EVENT_TYPES));
        try {
            ConversationView result =
                    supervisorChatService.executeSupervisorTurn(
                            turn,
                            (eventType, payload) ->
                                    emitSseEvent(writer, connected, eventType, payload));
            log.info(
                    "[对话受理] 主智能体流式对话完成 sseConnected={} costMs={}",
                    connected.get(),
                    LogSupport.costMs(start));
            emitSseEvent(
                    writer,
                    connected,
                    "complete",
                    filterSessionEvents(result, SLIM_EVENT_TYPES));
        } catch (RuntimeException exception) {
            log.error(
                    "[对话受理] 主智能体流式对话生成异常 sseConnected={} costMs={}",
                    connected.get(),
                    LogSupport.costMs(start),
                    exception);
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
    }

    /**
     * 图片附件前置识别：filePath 非空时读取文件并调用图像识别，用识别文本替换 content 参与后续路由。
     */
    private ImagePreprocessOutcome preprocessImageAttachment(
            String conversationId, ChatMessageRequest request, String operNo, String nodeNo) {
        if (request.filePath() == null || request.filePath().isBlank()) {
            log.debug("无图片附件，跳过前置识别, conversationId={}, requestId={}",
                    conversationId, request.requestId());
            return new ImagePreprocessOutcome(request, null);
        }
        try {
            log.info("开始图片前置识别, conversationId={}, requestId={}, filePath={}",
                    conversationId, request.requestId(), LogSupport.summary(request.filePath()));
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
                log.info("图片识别成功，content 已替换为识别结果, conversationId={}, requestId={}, aigcLogId={}",
                        conversationId, request.requestId(), recognized.getLogId());
            } else {
                log.warn("图片识别结果为空，保留原始 content, conversationId={}, requestId={}, aigcLogId={}",
                        conversationId, request.requestId(), recognized.getLogId());
            }
            return new ImagePreprocessOutcome(effectiveRequest, recognized.getLogId());
        } catch (Exception e) {
            log.warn("图片识别失败，保留原始 content, conversationId={}, requestId={}, filePath={}, error={}",
                    conversationId, request.requestId(), LogSupport.summary(request.filePath()),
                    LogSupport.error(e));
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
                    "意图识别结果: conversationId={}, intent={}, confidence={}",
                    conversationId,
                    intent.intent(),
                    intent.confidence());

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
            log.error("保存意图识别日志失败", e);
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
            log.error("更新意图识别日志失败", e);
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
                        log.debug("AsyncContext 已关闭: {}", LogSupport.error(e));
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
                view.waitingHumanCount(), view.waitingAsyncJobCount());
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
                t.modelName(), t.activeAsyncJob());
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
            log.warn("构建上下文 JSON 失败: {}", LogSupport.error(e));
            return null;
        }
    }

    /** 图片预处理后的请求和对应识别日志。 */
    private record ImagePreprocessOutcome(ChatMessageRequest request, Long aigcLogId) {}

    /** 路由后的请求和追问短路标记。 */
    private record RoutingOutcome(ChatMessageRequest request, boolean followupShortCircuit) {}

   
       
}
