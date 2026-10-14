package com.agentscope.platform.api;



import com.agentscope.platform.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.service.PlatformQueryService;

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

/** AgentQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/agents")
@lombok.RequiredArgsConstructor
public class AgentQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    /** 处理 listAgents 对应的业务逻辑。 */
    @GetMapping
    public List<AgentView> listAgents() {
        return queryService.listAgents();
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{agentId}")
    public AgentView getAgent(@PathVariable String agentId) {
        return queryService.getAgent(agentId);
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentView createAgent(@Valid @RequestBody AgentCreateRequest request) {
        return commandService.createAgent(request);
    }

    /** 更新目标记录的业务状态。 */
    @PutMapping("/{agentId}")
    public AgentView updateAgent(
            @PathVariable String agentId, @Valid @RequestBody AgentUpdateRequest request) {
        return commandService.updateAgent(agentId, request);
    }

    /** 处理 replaceBindings 对应的业务逻辑。 */
    @PutMapping("/{agentId}/skills")
    public AgentView replaceBindings(
            @PathVariable String agentId, @Valid @RequestBody AgentBindingUpdateRequest request) {
        return commandService.replaceAgentBindings(agentId, request);
    }
}
