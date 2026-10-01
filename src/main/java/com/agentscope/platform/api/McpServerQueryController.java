package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.api.dto.McpServerInput;
import com.agentscope.platform.api.dto.McpTestResult;
import com.agentscope.platform.application.McpConnectionTestService;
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
@RequestMapping("/api/v1/mcp-servers")
public class McpServerQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    private final McpConnectionTestService connectionTestService;

    public McpServerQueryController(
            PlatformQueryService queryService,
            PlatformCommandService commandService,
            McpConnectionTestService connectionTestService) {
        this.queryService = queryService;
        this.commandService = commandService;
        this.connectionTestService = connectionTestService;
    }

    @GetMapping
    public List<McpServerView> listMcpServers() {
        return queryService.listMcpServers();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public McpServerView createMcpServer(@Valid @RequestBody McpServerInput input) {
        return commandService.createMcpServer(input);
    }

    @PutMapping("/{serverId}")
    public McpServerView updateMcpServer(
            @PathVariable String serverId,
            @Valid @RequestBody McpServerInput input) {
        return commandService.updateMcpServer(serverId, input);
    }

    @PostMapping("/{serverId}/test")
    public McpTestResult testMcpServer(@PathVariable String serverId) {
        return connectionTestService.test(serverId);
    }
}
