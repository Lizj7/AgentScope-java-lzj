package com.hzbank.risk.newsagent.config.platform;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 受控工作流智能体入口前置轻量准入门禁配置。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "platform.workflow-intake-gate")
public class WorkflowIntakeGateProperties {

    /** 是否启用受控工作流智能体入口前置准入门禁（默认开启）。 */
    private boolean enabled = true;

    /** 触发第二层轻量 LLM 准入判定的最大输入字符数；超过该长度（如长新闻粘贴）直接放行，零额外延迟。 */
    private int maxLlmCheckChars = 120;

    /** 第二层轻量 LLM 准入判定的超时时间（毫秒）；超时严格 fail-open 放行，防误拦正常业务。 */
    private long llmTimeoutMs = 3000L;
}
