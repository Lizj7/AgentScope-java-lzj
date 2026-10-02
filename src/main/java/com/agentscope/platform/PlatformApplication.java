package com.agentscope.platform;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.mcp.McpServerLauncher;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PlatformProperties.class)
public class PlatformApplication {

    public static void main(String[] args) {
        java.util.Optional<String> mcpServer = McpServerLauncher.mode(args);
        if (mcpServer.isPresent()) {
            McpServerLauncher.run(mcpServer.get(), args, System.in, System.out);
            return;
        }
        SpringApplication.run(PlatformApplication.class, args);
    }
}
