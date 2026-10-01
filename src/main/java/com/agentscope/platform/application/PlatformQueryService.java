package com.agentscope.platform.application;

import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.AgentViews.AgentView;
import com.agentscope.platform.api.dto.CustomerRelationView;
import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.api.dto.RunView;
import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.AgentQueryRepository;
import com.agentscope.platform.persistence.CustomerRelationQueryRepository;
import com.agentscope.platform.persistence.McpServerQueryRepository;
import com.agentscope.platform.persistence.RunQueryRepository;
import com.agentscope.platform.persistence.SessionQueryRepository;
import com.agentscope.platform.persistence.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.SkillQueryRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PlatformQueryService {

    private final SkillQueryRepository skillRepository;

    private final AgentQueryRepository agentRepository;

    private final McpServerQueryRepository mcpServerRepository;

    private final RunQueryRepository runRepository;

    private final SessionQueryRepository sessionRepository;

    private final SkillBuilderQueryRepository skillBuilderRepository;

    private final CustomerRelationQueryRepository customerRelationRepository;

    public PlatformQueryService(
            SkillQueryRepository skillRepository,
            AgentQueryRepository agentRepository,
            McpServerQueryRepository mcpServerRepository,
            RunQueryRepository runRepository,
            SessionQueryRepository sessionRepository,
            SkillBuilderQueryRepository skillBuilderRepository,
            CustomerRelationQueryRepository customerRelationRepository) {
        this.skillRepository = skillRepository;
        this.agentRepository = agentRepository;
        this.mcpServerRepository = mcpServerRepository;
        this.runRepository = runRepository;
        this.sessionRepository = sessionRepository;
        this.skillBuilderRepository = skillBuilderRepository;
        this.customerRelationRepository = customerRelationRepository;
    }

    public List<SkillView> listSkills() {
        return skillRepository.findAll();
    }

    public SkillView getSkill(String skillId) {
        return skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
    }

    public List<AgentView> listAgents() {
        return agentRepository.findAll();
    }

    public AgentView getAgent(String agentId) {
        return agentRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
    }

    public List<McpServerView> listMcpServers() {
        return mcpServerRepository.findAll();
    }

    public List<RunView> listRuns() {
        return runRepository.findRecent();
    }

    public RunView getRun(String runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent run not found"));
    }

    public List<AgentSessionView> listSessions() {
        return sessionRepository.findRecent();
    }

    public AgentSessionView getSession(String sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent session not found"));
    }

    public List<SkillBuilderSessionView> listSkillBuilderSessions() {
        return skillBuilderRepository.findRecent();
    }

    public SkillBuilderSessionView getSkillBuilderSession(String sessionId) {
        return skillBuilderRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SKILL builder session not found"));
    }

    public List<CustomerRelationView> listCustomerRelations(String keyword) {
        return customerRelationRepository.findActive(keyword);
    }
}
