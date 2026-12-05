package com.hzbank.risk.newsagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * 配置文件配置项
 *
 * @author 小李白
 * @since 2022-09-07
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "translation")
public class TranslationProperties {

    private boolean enableLog = true;

    private boolean enableDebug = false;

    private String labelForAutoTrimSuffix = "Cn";

}
