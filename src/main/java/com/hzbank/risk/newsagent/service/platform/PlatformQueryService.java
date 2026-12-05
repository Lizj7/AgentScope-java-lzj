package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentView;
import com.hzbank.risk.newsagent.dto.platform.McpServerView;
import com.hzbank.risk.newsagent.dto.platform.RunView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderSessionView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.repository.platform.AgentQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.McpServerQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.RunQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillBuilderQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillQueryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** PlatformQueryService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional(readOnly = true)
@lombok.RequiredArgsConstructor
public class PlatformQueryService {

    private final SkillQueryRepository skillRepository;

    private final AgentQueryRepository agentRepository;

    private final McpServerQueryRepository mcpServerRepository;

    private final RunQueryRepository runRepository;

    private final SessionQueryRepository sessionRepository;

    private final SkillBuilderQueryRepository skillBuilderRepository;

    private final OperBaseInfo operBaseInfo;

    /** 处理 listSkills 对应的业务逻辑，按角色分组筛选（空列表时查询全部）。 */
    public List<SkillView> listSkills(List<String> roleNos) {
        if (roleNos == null || roleNos.isEmpty()) {
            return skillRepository.findAll();
        }
        return skillRepository.findAllByRoleNos(roleNos);
    }

    /** 读取当前对象的配置或业务属性。 */
    public SkillView getSkill(String skillId) {
        return skillRepository
                .findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND));
    }

    /** 处理 listAgents 对应的业务逻辑，按角色分组筛选（空列表时查询全部）。 */
    public List<AgentView> listAgents(List<String> roleNos) {
        if (roleNos == null || roleNos.isEmpty()) {
            return agentRepository.findAll();
        }
        return agentRepository.findAllByRoleNos(roleNos);
    }

    /** 读取当前对象的配置或业务属性。 */
    public AgentView getAgent(String agentId) {
        return agentRepository
                .findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND));
    }

    /** 处理 listMcpServers 对应的业务逻辑。 */
    public List<McpServerView> listMcpServers() {
        return mcpServerRepository.findAll();
    }

    /** 处理 listRuns 对应的业务逻辑。 */
    public List<RunView> listRuns() {
        return runRepository.findRecent();
    }

    /** 读取当前对象的配置或业务属性。 */
    public RunView getRun(String runId) {
        return runRepository
                .findById(runId)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorMessages.AGENT_RUN_NOT_FOUND));
    }

    /** 处理 listSessions 对应的业务逻辑，仅返回当前操作员的会话。 */
    public List<AgentSessionView> listSessions() {
        return sessionRepository.findRecent(operBaseInfo.getOperNo());
    }

    /** 读取当前操作员的会话详情（带 operNo 过滤防越权）。 */
    public AgentSessionView getSession(String sessionId) {
        return sessionRepository
                .findUser(sessionId, operBaseInfo.getOperNo())
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorMessages.AGENT_SESSION_NOT_FOUND));
    }

    /** 处理 listSkillBuilderSessions 对应的业务逻辑。 */
    public List<SkillBuilderSessionView> listSkillBuilderSessions() {
        return skillBuilderRepository.findRecent();
    }

    /** 查询指定 SKILL 构建会话详情。 */
    public SkillBuilderSessionView getSkillBuilderSession(String sessionId) {
        return skillBuilderRepository
                .findById(sessionId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("SKILL builder session not found"));
    }
}
