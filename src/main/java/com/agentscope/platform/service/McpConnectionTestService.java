package com.agentscope.platform.service;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.dto.McpServerView;
import com.agentscope.platform.dto.McpTestResult;
import com.agentscope.platform.dto.McpTestResult.McpToolView;
import com.agentscope.platform.persistence.repository.McpServerQueryRepository;
import com.agentscope.platform.runtime.McpClientFactory;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** McpConnectionTestService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional(readOnly = true)
@lombok.RequiredArgsConstructor
public class McpConnectionTestService {

    private final McpServerQueryRepository repository;

    private final McpClientFactory clientFactory;

    /** 处理 test 对应的业务逻辑。 */
    public McpTestResult test(String serverId) {
        McpServerView server =
                repository
                        .findById(serverId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.MCP_SERVER_NOT_FOUND));
        try {
            List<McpToolView> tools = clientFactory.testConnection(toBinding(server));
            return new McpTestResult("ok", server.name(), tools);
        } catch (RuntimeException exception) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorMessages.MCP_CONNECTION_FAILED + safeReason(exception));
        }
    }

    /** 转换为目标业务数据格式。 */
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

    /** 处理 safeReason 对应的业务逻辑。 */
    private String safeReason(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null
                && message.startsWith(ErrorMessages.MISSING_MCP_ENVIRONMENT_VARIABLES)) {
            return message;
        }
        return ErrorMessages.MCP_CONNECTION_CHECK;
    }
}
