package com.agentscope.platform.runtime;

import com.agentscope.platform.persistence.RuntimeConfigurationRepository;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.skill.repository.AgentSkillRepositoryInfo;
import io.agentscope.harness.agent.skill.RuntimeContextSkillRepository;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SessionPinnedSkillRepository implements RuntimeContextSkillRepository {

    private final RuntimeConfigurationRepository configurationRepository;

    public SessionPinnedSkillRepository(RuntimeConfigurationRepository configurationRepository) {
        this.configurationRepository = configurationRepository;
    }

    @Override
    public List<AgentSkill> getAllSkills(RuntimeContext context) {
        if (context == null || context.getSessionId() == null) {
            throw new IllegalArgumentException("Runtime session id is required for pinned SKILLs");
        }
        return configurationRepository.findPinnedSkills(context.getSessionId()).stream()
                .map(this::toAgentSkill)
                .toList();
    }

    @Override
    public AgentSkill getSkill(String name) {
        return null;
    }

    @Override
    public List<String> getAllSkillNames() {
        return List.of();
    }

    @Override
    public List<AgentSkill> getAllSkills() {
        return List.of();
    }

    @Override
    public boolean save(List<AgentSkill> skills, boolean overwrite) {
        return false;
    }

    @Override
    public boolean delete(String name) {
        return false;
    }

    @Override
    public boolean skillExists(String name) {
        return false;
    }

    @Override
    public AgentSkillRepositoryInfo getRepositoryInfo() {
        return new AgentSkillRepositoryInfo("session-pinned", "agentscope_platform", false);
    }

    @Override
    public String getSource() {
        return "session-pinned";
    }

    @Override
    public void setWriteable(boolean writeable) {
        if (writeable) {
            throw new UnsupportedOperationException("Session-pinned SKILL repository is read-only");
        }
    }

    @Override
    public boolean isWriteable() {
        return false;
    }

    private AgentSkill toAgentSkill(SkillPackage skill) {
        LinkedHashMap<String, String> resources = new LinkedHashMap<>();
        skill.assets().forEach(asset -> resources.put(asset.relativePath(), asset.content()));
        return new AgentSkill(
                skill.name(),
                skill.description(),
                skill.markdown(),
                resources,
                "database:" + skill.versionId());
    }
}
