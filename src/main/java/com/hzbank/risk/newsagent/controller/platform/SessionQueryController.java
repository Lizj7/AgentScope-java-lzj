package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.HumanInteractionResponse;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.SessionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.service.platform.RuntimeCommandService;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService;

import jakarta.validation.Valid;

import java.util.List;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** SessionQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/sessions")
@lombok.RequiredArgsConstructor
@Slf4j
public class SessionQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    private final OperBaseInfo operBaseInfo;
    private final WorkflowIntakeGateService intakeGate;
    private final ChatRepository chatRepository;

    /** 注入运行时命令服务（可选装配）。 */
    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    /** 创建智能体会话，并在事务提交后异步提交执行。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentSessionView createSession(@Valid @RequestBody SessionCreateRequest request) {
        String operNo = operBaseInfo.getOperNo();
        if (request.conversationId() != null && !request.conversationId().isBlank()) {
            if (operNo == null || operNo.isBlank()) {
                throw new ApiRequestException(HttpStatus.NOT_FOUND, ErrorMessages.CHAT_CONVERSATION_NOT_FOUND);
            }
            chatRepository.findUser(request.conversationId(), operNo);
        }
        // 独立建会话接口没有聊天消息身份，拒绝时沿用 422 业务响应，不能伪造会话或回写对话。
        String content = request.rawInputText() == null || request.rawInputText().isBlank()
                ? request.inputText() : request.rawInputText();
        var decision = intakeGate.evaluate(request.agentId(), content, false, request.conversationId());
        if (!decision.accepted()) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, decision.directReply());
        }
        return commandService.createSession(request, operNo, operBaseInfo.getNodeNo());
    }

    /** 查询智能体会话列表。 */
    @GetMapping
    public List<AgentSessionView> listSessions() {
        return queryService.listSessions();
    }

    /** 查询单个智能体会话详情。 */
    @GetMapping("/{sessionId}")
    public AgentSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSession(sessionId);
    }

    /** 重试已失败的智能体会话，并在事务提交后异步恢复执行。 */
    @PostMapping("/{sessionId}/retry")
    public AgentSessionView retrySession(@PathVariable String sessionId) {
        return commandService.retrySession(sessionId);
    }

    /** 提交人工检查点响应，并在事务提交后异步恢复智能体会话执行。 */
    @PostMapping("/{sessionId}/interactions/{interactionId}/respond")
    public AgentSessionView respondHumanInteraction(
            @PathVariable String sessionId,
            @PathVariable String interactionId,
            @Valid @RequestBody HumanInteractionResponse response) {
        return commandService.respondHumanInteraction(sessionId, interactionId, response);
    }

    /** 用户手动停止会话：立即中断执行线程并标记终态。 */
    @PostMapping("/{sessionId}/stop")
    public AgentSessionView stopSession(@PathVariable String sessionId) {
        log.info("Stop agent session request: {}", sessionId);
        return commandService.stopSession(sessionId);
    }
}
