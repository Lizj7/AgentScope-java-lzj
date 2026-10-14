package com.agentscope.mcp;

import com.agentscope.platform.mcp.business.BusinessFundRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** McpHttpConfiguration 组件装配配置。 */
@Configuration(proxyBeanMethods = false)
public class McpHttpConfiguration {

    /** 处理 customerRelationsHttp 对应的业务逻辑。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint customerRelationsHttp(
            CustomerRelationMcpServer tools, ObjectMapper mapper, McpHttpProperties properties) {
        return new McpHttpEndpoint(
                CustomerRelationMcpServer.SERVER_NAME,
                CustomerRelationMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 处理 businessFundRelationsHttp 对应的业务逻辑。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint businessFundRelationsHttp(
            BusinessFundRelationMcpServer tools,
            ObjectMapper mapper,
            McpHttpProperties properties) {
        return new McpHttpEndpoint(
                BusinessFundRelationMcpServer.SERVER_NAME,
                BusinessFundRelationMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 处理 riskExposuresHttp 对应的业务逻辑。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint riskExposuresHttp(
            RiskExposureMcpServer tools, ObjectMapper mapper, McpHttpProperties properties) {
        return new McpHttpEndpoint(
                RiskExposureMcpServer.SERVER_NAME,
                RiskExposureMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 处理 mcpAccessFilter 对应的业务逻辑。 */
    @Bean
    FilterRegistrationBean<McpHttpAccessFilter> mcpAccessFilter(McpHttpProperties properties) {
        FilterRegistrationBean<McpHttpAccessFilter> registration =
                new FilterRegistrationBean<>(new McpHttpAccessFilter(properties));
        registration.addUrlPatterns("/mcp/*");
        registration.setAsyncSupported(true);
        registration.setOrder(0);
        return registration;
    }
}
