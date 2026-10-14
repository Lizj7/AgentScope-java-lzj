package com.agentscope.mcp;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.McpTransports;
import com.agentscope.platform.mcp.McpToolResultFactory;
import com.agentscope.platform.mcp.business.BusinessFundRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

/** McpToolConfiguration 组件装配配置。 */
@Configuration(proxyBeanMethods = false)
@Import({
    McpToolResultFactory.class,
    CustomerRelationMcpServer.class,
    BusinessFundRelationMcpServer.class,
    RiskExposureMcpServer.class
})
public class McpToolConfiguration {

    /** 校验上游服务地址并装配使用独立超时与高精度金额解析的 HTTP 客户端。 */
    @Bean
    public PlatformDataClient platformDataClient(
            PlatformDataClientProperties properties, ObjectMapper mapper) {
        URI base = URI.create(properties.getBaseUrl());
        if (!List.of(McpTransports.HTTP, "https").contains(base.getScheme())
                || base.getHost() == null
                || base.getUserInfo() != null
                || base.getQuery() != null
                || base.getFragment() != null
                || (base.getPath() != null
                        && !base.getPath().isEmpty()
                        && !base.getPath().equals("/"))) {
            throw new IllegalStateException(
                    ErrorMessages
                            .MCP_PLATFORM_BASE_URL_MUST_BE_AN_HTTP_S_ORIGIN_WITHOUT_CREDENTIALS);
        }
        if (properties.getToken().isBlank()) {
            throw new IllegalStateException(ErrorMessages.MCP_PLATFORM_DATA_TOKEN_IS_REQUIRED);
        }
        Duration timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
        // 禁止重定向，确保服务凭据只发送给配置的上游平台。
        HttpClient httpClient =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        RestClient client =
                RestClient.builder()
                        .baseUrl(base.resolve("/").toString())
                        .requestFactory(requestFactory)
                        .messageConverters(
                                converters -> {
                                    converters.removeIf(
                                            converter ->
                                                    converter
                                                            instanceof
                                                            MappingJackson2HttpMessageConverter);
                                    converters.add(
                                            new MappingJackson2HttpMessageConverter(
                                                    mapper.copy()
                                                            .enable(
                                                                    DeserializationFeature
                                                                            .USE_BIG_DECIMAL_FOR_FLOATS)));
                                })
                        .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getToken())
                        .build();
        return new PlatformDataClient(client);
    }

    /** 处理 platformDataHealthIndicator 对应的业务逻辑。 */
    @Bean
    PlatformDataHealthIndicator platformDataHealthIndicator(PlatformDataClient client) {
        return new PlatformDataHealthIndicator(client);
    }
}
