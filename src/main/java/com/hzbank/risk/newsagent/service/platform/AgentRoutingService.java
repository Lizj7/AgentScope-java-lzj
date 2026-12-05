package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.repository.platform.AgentRoutingConfigRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Agent 路由服务
 * 根据意图类型动态路由到对应的 Agent（直接读取数据库，无缓存）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentRoutingService {

    private final AgentRoutingConfigRepository routingConfigRepository;

    /**
     * 根据意图类型获取 Agent ID
     * 
     * @param intentType 意图类型（RISK_ANALYSIS/WORK_ASSISTANT/FOLLOWUP_QUERY）
     * @return Agent ID，如果没有配置则返回 null
     */
    public Optional<String> getAgentByIntent(String intentType) {
        if (intentType == null || intentType.isBlank()) {
            return Optional.empty();
        }

        // 直接查数据库
        Optional<String> agentId = routingConfigRepository.findAgentIdByIntent(intentType);
        
        log.debug("从数据库加载，intentType={}, agentId={}", intentType, agentId.orElse("null"));
        return agentId;
    }
}
