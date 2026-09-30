package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessions")
public class SessionQueryController {

    private final PlatformQueryService queryService;

    public SessionQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<AgentSessionView> listSessions() {
        return queryService.listSessions();
    }

    @GetMapping("/{sessionId}")
    public AgentSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSession(sessionId);
    }
}
