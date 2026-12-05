package com.hzbank.risk.newsagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 意图识别配置属性（100% AI 识别）
 */
@Data
@Component
@ConfigurationProperties(prefix = "agent.intent-recognition")
public class IntentRecognitionProperties {
    // 当前无配置项，保留类结构以便未来扩展
}
