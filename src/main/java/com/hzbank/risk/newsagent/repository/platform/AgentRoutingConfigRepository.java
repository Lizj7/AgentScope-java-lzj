package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.AgentRoutingConfigEntity;
import com.hzbank.risk.newsagent.mapper.platform.AgentRoutingConfigMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** AgentRoutingConfig 持久层适配器。 */
@Repository
@RequiredArgsConstructor
public class AgentRoutingConfigRepository {

    private final AgentRoutingConfigMapper mapper;

    /**
     * 根据意图类型获取 Agent ID
     */
    public Optional<String> findAgentIdByIntent(String intentType) {
        return mapper.selectList(new LambdaQueryWrapper<AgentRoutingConfigEntity>()
                .eq(AgentRoutingConfigEntity::getIntentType, intentType)
                .eq(AgentRoutingConfigEntity::getEnabled, true)
                .orderByDesc(AgentRoutingConfigEntity::getPriority)
                .last("LIMIT 1"))
            .stream()
            .findFirst()
            .map(AgentRoutingConfigEntity::getAgentId);
    }
}
