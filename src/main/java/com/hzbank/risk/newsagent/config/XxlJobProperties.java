package com.hzbank.risk.newsagent.config;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;

/**
 * xxl-job 配置
 *
 * @author yf014
 */
@Getter
@RefreshScope
@ConfigurationProperties(prefix = "xxl.job")
public class XxlJobProperties {

    @Setter
    private String accessToken;

    private final XxlJobProperties.Admin admin = new XxlJobProperties.Admin();

    private final XxlJobProperties.Executor executor = new XxlJobProperties.Executor();

    @Data
    public static class Admin {

        private String addresses;

        Admin() {
        }

    }

    @Data
    public static class Executor {

        Executor() {
        }

        private String appname;

        private String address;

        private String ip;

        private int port;

        private String logPath;

        private int logRetentionDays;

    }

}
