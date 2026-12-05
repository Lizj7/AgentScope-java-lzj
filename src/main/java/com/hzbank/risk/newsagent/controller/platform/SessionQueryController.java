package com.hzbank.risk.newsagent.controller.platform;



import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.HumanInteractionResponse;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.SessionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.service.platform.RuntimeCommandService;

import jakarta.validation.Valid;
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

import java.util.List;

/** SessionQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/sessions")
@lombok.RequiredArgsConstructor
@Slf4j
public class SessionQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    private final OperBaseInfo operBaseInfo;

    /** 注入运行时命令服务（可选装配）。 */
    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    /** 创建智能体会话，并在事务提交后异步提交执行。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentSessionView createSession(@Valid @RequestBody SessionCreateRequest request) {
        log.info("Agent提问入参:{}",request.toString());
        String operNo = operBaseInfo.getOperNo();
        String nodeNo = operBaseInfo.getNodeNo();
        AgentSessionView session = commandService.createSession(request,operNo,nodeNo);
        log.info("Agent提问出参:{}",session);
        return session;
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
