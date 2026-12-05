package com.hzbank.risk.newsagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 智能体配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "agent")
public class AgentProperties {
    
    /**
     * 默认舆情分析智能体 ID
     */
    private String defaultRiskAgentId;
    
    /**
     * 默认使用的模型名称（为空时回退至 platform.llm-model）
     */
    private String defaultModelName = "";

    /**
     * 未命中具体业务意图时的兜底路由意图标识（对应 pmg_agent_routing_config.intent_type）
     */
    private String defaultFallbackIntent = "PLATFORM";

    /**
     * 是否启用意图识别
     */
    private boolean intentRecognitionEnabled = true;
}
