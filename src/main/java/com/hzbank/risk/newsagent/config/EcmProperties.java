package com.hzbank.risk.newsagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;

/**
 * @author yf014
 */
@Data
@RefreshScope
@ConfigurationProperties(prefix = "ecm")
public class EcmProperties {

    private String subsysCode;

    private String accessKey;

    private String secretKey;

    private String msUa;

    private String fileUa;

}
