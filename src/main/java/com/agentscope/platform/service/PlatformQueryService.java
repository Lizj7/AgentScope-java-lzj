package com.agentscope.platform.service;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.dto.CustomerRelationView;
import com.agentscope.platform.dto.McpServerView;
import com.agentscope.platform.dto.RunView;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.repository.AgentQueryRepository;
import com.agentscope.platform.persistence.repository.CustomerRelationQueryRepository;
import com.agentscope.platform.persistence.repository.McpServerQueryRepository;
import com.agentscope.platform.persistence.repository.RunQueryRepository;
import com.agentscope.platform.persistence.repository.SessionQueryRepository;
import com.agentscope.platform.persistence.repository.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.repository.SkillQueryRepository;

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

    private final CustomerRelationQueryRepository customerRelationRepository;

    /** 处理 listSkills 对应的业务逻辑。 */
    public List<SkillView> listSkills() {
        return skillRepository.findAll();
    }

    /** 读取当前对象的配置或业务属性。 */
    public SkillView getSkill(String skillId) {
        return skillRepository
                .findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND));
    }

    /** 处理 listAgents 对应的业务逻辑。 */
    public List<AgentView> listAgents() {
        return agentRepository.findAll();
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

    /** 处理 listSessions 对应的业务逻辑。 */
    public List<AgentSessionView> listSessions() {
        return sessionRepository.findRecent();
    }

    /** 读取当前对象的配置或业务属性。 */
    public AgentSessionView getSession(String sessionId) {
        return sessionRepository
                .findById(sessionId)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorMessages.AGENT_SESSION_NOT_FOUND));
    }

    /** 处理 listSkillBuilderSessions 对应的业务逻辑。 */
    public List<SkillBuilderSessionView> listSkillBuilderSessions() {
        return skillBuilderRepository.findRecent();
    }

    /** 读取当前对象的配置或业务属性。 */
    public SkillBuilderSessionView getSkillBuilderSession(String sessionId) {
        return skillBuilderRepository
                .findById(sessionId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("SKILL builder session not found"));
    }

    /** 处理 listCustomerRelations 对应的业务逻辑。 */
    public List<CustomerRelationView> listCustomerRelations(String keyword) {
        return customerRelationRepository.findActive(keyword);
    }
}
