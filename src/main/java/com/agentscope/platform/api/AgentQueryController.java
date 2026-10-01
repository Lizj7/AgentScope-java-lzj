package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.AgentViews.AgentView;
import com.agentscope.platform.api.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.application.PlatformCommandService;
import com.agentscope.platform.application.PlatformQueryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agents")
public class AgentQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    public AgentQueryController(
            PlatformQueryService queryService,
            PlatformCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    @GetMapping
    public List<AgentView> listAgents() {
        return queryService.listAgents();
    }

    @GetMapping("/{agentId}")
    public AgentView getAgent(@PathVariable String agentId) {
        return queryService.getAgent(agentId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentView createAgent(@Valid @RequestBody AgentCreateRequest request) {
        return commandService.createAgent(request);
    }

    @PutMapping("/{agentId}")
    public AgentView updateAgent(
            @PathVariable String agentId,
            @Valid @RequestBody AgentUpdateRequest request) {
        return commandService.updateAgent(agentId, request);
    }

    @PutMapping("/{agentId}/skills")
    public AgentView replaceBindings(
            @PathVariable String agentId,
            @Valid @RequestBody AgentBindingUpdateRequest request) {
        return commandService.replaceAgentBindings(agentId, request);
    }
}
