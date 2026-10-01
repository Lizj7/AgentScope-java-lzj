package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.api.dto.McpTestResult;
import com.agentscope.platform.api.dto.McpTestResult.McpToolView;
import com.agentscope.platform.persistence.McpServerQueryRepository;
import com.agentscope.platform.runtime.McpClientFactory;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class McpConnectionTestService {

    private final McpServerQueryRepository repository;

    private final McpClientFactory clientFactory;

    public McpConnectionTestService(
            McpServerQueryRepository repository,
            McpClientFactory clientFactory) {
        this.repository = repository;
        this.clientFactory = clientFactory;
    }

    public McpTestResult test(String serverId) {
        McpServerView server = repository.findById(serverId)
                .orElseThrow(() -> new ResourceNotFoundException("MCP server not found"));
        try {
            List<McpToolView> tools = clientFactory.testConnection(toBinding(server));
            return new McpTestResult("ok", server.name(), tools);
        } catch (RuntimeException exception) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "MCP connection failed: " + safeReason(exception));
        }
    }

    private McpBinding toBinding(McpServerView server) {
        return new McpBinding(
                server.id(),
                server.name(),
                server.transport(),
                server.command(),
                server.argsJson(),
                server.url(),
                server.cwd(),
                server.envRefsJson(),
                server.headerEnvRefsJson(),
                server.toolAllowlistJson(),
                server.executionTimeout());
    }

    private String safeReason(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null && message.startsWith("Missing MCP environment variables:")) {
            return message;
        }
        return exception.getClass().getSimpleName();
    }
}
