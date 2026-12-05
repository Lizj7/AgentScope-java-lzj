package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.skill.repository.AgentSkillRepositoryInfo;
import io.agentscope.harness.agent.skill.RuntimeContextSkillRepository;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;

/** SessionPinnedSkillRepository 持久层聚合适配器，协调持久化结果与业务对象转换。 */
@Component
@lombok.RequiredArgsConstructor
public class SessionPinnedSkillRepository implements RuntimeContextSkillRepository {

    private final RuntimeConfigurationRepository configurationRepository;

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public List<AgentSkill> getAllSkills(RuntimeContext context) {
        if (context == null || context.getSessionId() == null) {
            throw new IllegalArgumentException(
                    ErrorMessages.RUNTIME_SESSION_ID_IS_REQUIRED_FOR_PINNED_SKILLS);
        }
        return configurationRepository.findPinnedSkills(context.getSessionId()).stream()
                .map(this::toAgentSkill)
                .toList();
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public AgentSkill getSkill(String name) {
        return null;
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public List<String> getAllSkillNames() {
        return List.of();
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public List<AgentSkill> getAllSkills() {
        return List.of();
    }

    /** 处理 save 对应的业务逻辑。 */
    @Override
    public boolean save(List<AgentSkill> skills, boolean overwrite) {
        return false;
    }

    /** 按业务约束删除目标资源。 */
    @Override
    public boolean delete(String name) {
        return false;
    }

    /** 处理 skillExists 对应的业务逻辑。 */
    @Override
    public boolean skillExists(String name) {
        return false;
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public AgentSkillRepositoryInfo getRepositoryInfo() {
        return new AgentSkillRepositoryInfo("session-pinned", "agentscope_platform", false);
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public String getSource() {
        return "session-pinned";
    }

    /** 设置当前对象的配置或业务属性。 */
    @Override
    public void setWriteable(boolean writeable) {
        if (writeable) {
            throw new UnsupportedOperationException(
                    ErrorMessages.SESSION_PINNED_SKILL_REPOSITORY_IS_READ_ONLY);
        }
    }

    /** 判断当前对象是否满足指定业务条件。 */
    @Override
    public boolean isWriteable() {
        return false;
    }

    /** 转换为目标业务数据格式。 */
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
