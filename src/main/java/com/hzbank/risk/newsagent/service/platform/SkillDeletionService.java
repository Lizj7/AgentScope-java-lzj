package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** SkillDeletionService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional
@lombok.RequiredArgsConstructor
public class SkillDeletionService {

    private final SkillCommandRepository repository;

    /** 按业务约束删除目标资源。 */
    public void deleteSkill(String skillId) {
        lockSkill(skillId);
        requireUnbound(skillId, null);
        repository.deleteSkill(skillId);
    }

    /** 按业务约束删除目标资源。 */
    public void deleteVersion(String skillId, String versionId) {
        lockSkill(skillId);
        if (!repository.versionExists(skillId, versionId)) {
            throw new ResourceNotFoundException(ErrorMessages.SKILL_VERSION_NOT_FOUND);
        }
        requireUnbound(skillId, versionId);
        repository.deleteVersion(skillId, versionId);
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    private void lockSkill(String skillId) {
        repository
                .lockSkill(skillId)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND_176));
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireUnbound(String skillId, String versionId) {
        List<String> agents = repository.boundAgentNames(skillId, versionId);
        if (!agents.isEmpty()) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT,
                    Map.of(
                            "code",
                            "skill_in_use",
                            "agents",
                            agents,
                            "message",
                            "该 SKILL 或版本仍被智能体引用，请先在智能体编排中解除或更换绑定：" + String.join("、", agents)));
        }
    }
}
