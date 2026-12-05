package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.dto.platform.McpServerInput;
import com.hzbank.risk.newsagent.dto.platform.McpServerView;
import com.hzbank.risk.newsagent.dto.platform.McpTestResult;
import com.hzbank.risk.newsagent.service.platform.McpConnectionTestService;
import com.hzbank.risk.newsagent.service.platform.PlatformCommandService;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** McpServerQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/mcp-servers")
@lombok.RequiredArgsConstructor
public class McpServerQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    private final McpConnectionTestService connectionTestService;

    /** 处理 listMcpServers 对应的业务逻辑。 */
    @GetMapping
    public List<McpServerView> listMcpServers() {
        return queryService.listMcpServers();
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public McpServerView createMcpServer(@Valid @RequestBody McpServerInput input) {
        return commandService.createMcpServer(input);
    }

    /** 更新目标记录的业务状态。 */
    @PutMapping("/{serverId}")
    public McpServerView updateMcpServer(
            @PathVariable String serverId, @Valid @RequestBody McpServerInput input) {
        return commandService.updateMcpServer(serverId, input);
    }

    /** 处理 testMcpServer 对应的业务逻辑。 */
    @PostMapping("/{serverId}/test")
    public McpTestResult testMcpServer(@PathVariable String serverId) {
        return connectionTestService.test(serverId);
    }
}
