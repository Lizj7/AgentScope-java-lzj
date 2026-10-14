package com.agentscope.platform;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.mcp.McpServerLauncher;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** PlatformApplication 类型，封装当前模块的数据与行为。 */
@SpringBootApplication
@EnableConfigurationProperties(PlatformProperties.class)
public class PlatformApplication {

    /** 处理 main 对应的业务逻辑。 */
    public static void main(String[] args) {
        java.util.Optional<String> mcpServer = McpServerLauncher.mode(args);
        if (mcpServer.isPresent()) {
            McpServerLauncher.run(mcpServer.get(), args, System.in, System.out);
            return;
        }
        SpringApplication.run(PlatformApplication.class, args);
    }
}
