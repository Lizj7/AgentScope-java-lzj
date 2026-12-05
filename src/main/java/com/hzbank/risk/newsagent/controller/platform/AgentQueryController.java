package com.hzbank.risk.newsagent.controller.platform;



import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentBindingUpdateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentUpdateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentView;
// [LOCAL-DEV] 本地无行内 RoleService 远程鉴权服务，暂注释，回内网恢复
// import com.hzbank.risk.newsagent.service.common.persistent.RoleService;
import com.hzbank.risk.newsagent.service.platform.PlatformCommandService;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.util.ResultObject;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** AgentQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/agents")
@lombok.RequiredArgsConstructor
@Slf4j
public class AgentQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    // [LOCAL-DEV] 回内网恢复 RoleService 注入
    // private final RoleService roleService;

    /** 登录操作员上下文，用于在创建时获取当前操作员编号 operNo。 */
    private final OperBaseInfo operBaseInfo;

    /** 处理 listAgents 对应的业务逻辑。 */
    @GetMapping
    public ResultObject<List<AgentView>> listAgents(@RequestParam(required = false) String roleNo) {
        String operNo = operBaseInfo.getOperNo();
        log.info("智能体列表查询，操作员{} 入参:{}",operNo,roleNo);
        List<String> roleGroups;
        if (StrUtil.isBlank(roleNo)) {
            // [LOCAL-DEV] 本地未指定角色编号时返回全量智能体，回内网恢复按 RoleService 过滤
            // roleGroups = roleService.findAllRoleGroup(operNo);
            // if (CollUtil.isEmpty(roleGroups)) {
            //     throw new ApiRequestException(HttpStatus.FORBIDDEN, "当前操作员未分配任何角色分组");
            // }
            roleGroups = List.of();
        } else {
            // 显式传入角色编号时，直接以该角色编号作为查询条件
            roleGroups = CollUtil.newArrayList(roleNo);
        }
        return ResultObject.success(queryService.listAgents(roleGroups));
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
        // operNo 在 Controller 层从登录上下文获取，显式传入 Service
        String operNo = operBaseInfo.getOperNo();
        return commandService.createAgent(request, operNo);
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
