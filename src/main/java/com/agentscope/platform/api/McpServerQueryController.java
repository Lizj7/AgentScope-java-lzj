package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/mcp-servers")
public class McpServerQueryController {

    private final PlatformQueryService queryService;

    public McpServerQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<McpServerView> listMcpServers() {
        return queryService.listMcpServers();
    }
}
