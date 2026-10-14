package com.agentscope.platform.api;



import com.agentscope.platform.dto.RuntimeRequests.HumanInteractionResponse;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.service.PlatformQueryService;
import com.agentscope.platform.service.RuntimeCommandService;

import jakarta.validation.Valid;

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
public class SessionQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    /** 设置当前对象的配置或业务属性。 */
    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentSessionView createSession(@Valid @RequestBody SessionCreateRequest request) {
        return commandService.createSession(request);
    }

    /** 处理 listSessions 对应的业务逻辑。 */
    @GetMapping
    public List<AgentSessionView> listSessions() {
        return queryService.listSessions();
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{sessionId}")
    public AgentSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSession(sessionId);
    }

    /** 处理 retrySession 对应的业务逻辑。 */
    @PostMapping("/{sessionId}/retry")
    public AgentSessionView retrySession(@PathVariable String sessionId) {
        return commandService.retrySession(sessionId);
    }

    /** 处理 respond 对应的业务逻辑。 */
    @PostMapping("/{sessionId}/interactions/{interactionId}/respond")
    public AgentSessionView respond(
            @PathVariable String sessionId,
            @PathVariable String interactionId,
            @Valid @RequestBody HumanInteractionResponse response) {
        return commandService.respond(sessionId, interactionId, response);
    }
}
