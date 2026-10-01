package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.application.PlatformQueryService;
import com.agentscope.platform.application.RuntimeCommandService;
import com.agentscope.platform.api.dto.RuntimeRequests.HumanInteractionResponse;
import com.agentscope.platform.api.dto.RuntimeRequests.SessionCreateRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessions")
public class SessionQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    public SessionQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentSessionView createSession(@Valid @RequestBody SessionCreateRequest request) {
        return commandService.createSession(request);
    }

    @GetMapping
    public List<AgentSessionView> listSessions() {
        return queryService.listSessions();
    }

    @GetMapping("/{sessionId}")
    public AgentSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSession(sessionId);
    }

    @PostMapping("/{sessionId}/retry")
    public AgentSessionView retrySession(@PathVariable String sessionId) {
        return commandService.retrySession(sessionId);
    }

    @PostMapping("/{sessionId}/interactions/{interactionId}/respond")
    public AgentSessionView respond(
            @PathVariable String sessionId,
            @PathVariable String interactionId,
            @Valid @RequestBody HumanInteractionResponse response) {
        return commandService.respond(sessionId, interactionId, response);
    }
}
