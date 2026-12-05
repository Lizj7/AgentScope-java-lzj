package com.hzbank.risk.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * MCP 应用上下文测试
 * 
 * @author yf014
 */
@SpringBootTest
@ActiveProfiles("dev")
class McpApplicationTests {

    @Test
    void contextLoads() {
        // 验证 Spring 上下文能够正常加载
    }

    @Test
    void testPlatformDataClientProperties() {
        // 验证配置属性能否正确绑定
    }
}
