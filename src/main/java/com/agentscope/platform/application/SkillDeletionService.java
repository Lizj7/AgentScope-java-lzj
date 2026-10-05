package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.persistence.SkillCommandRepository;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SkillDeletionService {

    private final SkillCommandRepository repository;

    public SkillDeletionService(SkillCommandRepository repository) {
        this.repository = repository;
    }

    public void deleteSkill(String skillId) {
        lockSkill(skillId);
        requireUnbound(skillId, null);
        repository.deleteSkill(skillId);
    }

    public void deleteVersion(String skillId, String versionId) {
        lockSkill(skillId);
        if (!repository.versionExists(skillId, versionId)) {
            throw new ResourceNotFoundException("SKILL version not found");
        }
        requireUnbound(skillId, versionId);
        repository.deleteVersion(skillId, versionId);
    }

    private void lockSkill(String skillId) {
        repository.lockSkill(skillId).orElseThrow(() -> new ResourceNotFoundException("SKILL not found"));
    }

    private void requireUnbound(String skillId, String versionId) {
        List<String> agents = repository.boundAgentNames(skillId, versionId);
        if (!agents.isEmpty()) {
            throw new ApiRequestException(HttpStatus.CONFLICT, Map.of(
                    "code", "skill_in_use", "agents", agents,
                    "message", "该 SKILL 或版本仍被智能体引用，请先在智能体编排中解除或更换绑定："
                            + String.join("、", agents)));
        }
    }
}
