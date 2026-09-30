package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.AgentViews.AgentView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agents")
public class AgentQueryController {

    private final PlatformQueryService queryService;

    public AgentQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<AgentView> listAgents() {
        return queryService.listAgents();
    }

    @GetMapping("/{agentId}")
    public AgentView getAgent(@PathVariable String agentId) {
        return queryService.getAgent(agentId);
    }
}
