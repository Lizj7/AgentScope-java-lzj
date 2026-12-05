package com.hzbank.risk.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchClientAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

import java.util.Map;

/**
 * MCP 独立进程启动类
 * 故意排除数据源相关自动配置，不扫描主平台的 API 和运行时组件
 * 
 * @author yf014
 */
@SpringBootConfiguration
@ComponentScan("com.hzbank.risk.mcp")
@EnableAutoConfiguration(
        exclude = {
                DataSourceAutoConfiguration.class,
                DataSourceTransactionManagerAutoConfiguration.class,
                JdbcTemplateAutoConfiguration.class,
                ElasticsearchClientAutoConfiguration.class
        })
@EnableConfigurationProperties({McpHttpProperties.class, PlatformDataClientProperties.class})
@Import({McpToolConfiguration.class, McpHttpConfiguration.class})
public class McpApplication {

    /**
     * 主方法
     */
    public static void main(String[] args) {
        application().run(args);
    }

    /**
     * 创建 SpringApplication 实例
     */
    public static SpringApplication application() {
        SpringApplication application = new SpringApplication(McpApplication.class);
        application.setDefaultProperties(Map.of(
                "spring.config.name", "application-mcp",
                "spring.application.name", "risk-news-mcp"
        ));
        return application;
    }
}
