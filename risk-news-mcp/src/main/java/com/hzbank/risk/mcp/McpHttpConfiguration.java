package com.hzbank.risk.mcp;

import com.hzbank.risk.mcp.platform.common.RiskCommonMcpServer;
import com.hzbank.risk.mcp.platform.external.ExternalCommonMcpServer;
import com.hzbank.risk.mcp.platform.opinion.PublicOpinionAnalyzerMcpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** McpHttpConfiguration 组件装配配置。 */
@Configuration(proxyBeanMethods = false)
public class McpHttpConfiguration {

    private final McpHttpProperties properties;

    public McpHttpConfiguration(McpHttpProperties properties) {
        this.properties = properties;
    }

    /** 风险通用 MCP：百度千帆AI智能搜索，端点 /mcp/risk-common-mcp。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint riskCommonHttp(
            RiskCommonMcpServer tools, ObjectMapper mapper, McpHttpProperties properties) {
        return new McpHttpEndpoint(
                RiskCommonMcpServer.SERVER_NAME,
                RiskCommonMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 舆情分析 MCP：关联图谱查询 + 客户舆情排查宽表，端点 /mcp/public-opinion-analyzer。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint publicOpinionAnalyzerHttp(
            PublicOpinionAnalyzerMcpServer tools,
            ObjectMapper mapper,
            McpHttpProperties properties) {
        return new McpHttpEndpoint(
                PublicOpinionAnalyzerMcpServer.SERVER_NAME,
                PublicOpinionAnalyzerMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 外网/本地回归专用通用 MCP：免 Key 联网搜索 + 本地宽表客户查号，端点 /mcp/ext-common-mcp。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint extCommonHttp(
            ExternalCommonMcpServer tools, ObjectMapper mapper, McpHttpProperties properties) {
        return new McpHttpEndpoint(
                ExternalCommonMcpServer.SERVER_NAME,
                ExternalCommonMcpServer.INSTRUCTIONS,
                tools.tools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 外网/本地回归专用舆情 MCP：复用 5 个纯本地 TiDB 舆情工具（不含内网图谱），端点 /mcp/ext-opinion-analyzer。 */
    @Bean(destroyMethod = "close")
    McpHttpEndpoint extOpinionAnalyzerHttp(
            PublicOpinionAnalyzerMcpServer tools,
            ObjectMapper mapper,
            McpHttpProperties properties) {
        return new McpHttpEndpoint(
                "ext-opinion-analyzer",
                "External/local public opinion analysis toolset backed purely by local TiDB tables "
                        + "(search_risk_profile_by_industry, query_cust_info_by_cust_no, "
                        + "batch_query_cust_info_by_cust_nos, query_cust_updown_relations, news_save_data).",
                tools.externalLocalTools(),
                new JacksonMcpJsonMapper(mapper),
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
    }

    /** 处理 mcpAccessFilter 对应的业务逻辑。 */
    @Bean
    FilterRegistrationBean<McpHttpAccessFilter> mcpAccessFilter(McpHttpProperties properties) {
        FilterRegistrationBean<McpHttpAccessFilter> registration = new FilterRegistrationBean<>(
                new McpHttpAccessFilter(properties));
        registration.addUrlPatterns("/mcp/*");
        registration.setAsyncSupported(true);
        registration.setOrder(0);
        return registration;
    }

}
