package com.agentscope.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

import java.util.Map;

/** Standalone tool service; deliberately does not scan platform APIs or runtime workers. */
@SpringBootConfiguration
@EnableAutoConfiguration(
        exclude = {
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            JdbcTemplateAutoConfiguration.class
        })
@EnableConfigurationProperties({McpHttpProperties.class, PlatformDataClientProperties.class})
@Import({McpToolConfiguration.class, McpHttpConfiguration.class})
public class McpApplication {

    /** 处理 main 对应的业务逻辑。 */
    public static void main(String[] args) {
        application().run(args);
    }

    /** 处理 application 对应的业务逻辑。 */
    public static SpringApplication application() {
        SpringApplication application = new SpringApplication(McpApplication.class);
        application.setDefaultProperties(Map.of("spring.config.name", "application-mcp"));
        return application;
    }
}
