package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.transport.HttpTransport;
import io.agentscope.core.model.transport.HttpTransportConfig;
import io.agentscope.core.model.transport.HttpVersion;
import io.agentscope.core.model.transport.OkHttpTransport;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Shared gateway configuration for Agent runs and the SKILL builder. */
public final class OpenAIModelFactory {

    /**
     * 共享 OkHttp HTTP/1.1 传输层：
     * 规避 JDK 17 HttpClient(HTTP/2 + TLSv1.3) 在流式长连接下偶发 BUFFER_UNDERFLOW with EOF 挂起的问题，
     * 并复用连接池避免频繁创建/泄漏线程资源。
     */
    private static final HttpTransport SHARED_HTTP_TRANSPORT =
            OkHttpTransport.builder()
                    .config(
                            HttpTransportConfig.builder()
                                    .httpVersion(HttpVersion.HTTP_1_1)
                                    .connectTimeout(Duration.ofSeconds(30))
                                    .readTimeout(Duration.ofSeconds(180))
                                    .writeTimeout(Duration.ofSeconds(60))
                                    .streamIdleTimeout(Duration.ofSeconds(180))
                                    .build())
                    .build();

    /** 创建业务对象并返回处理结果。 */
    private OpenAIModelFactory() {}

    /**
     * 创建 LLM 模型实例，仅注入 x-session-id 附加请求头。
     *
     * @param properties   平台配置
     * @param modelName    模型名称
     * @param temperature  温度参数
     * @param stream       是否流式
     * @param sessionId    会话 ID（agent 路径为 taskSessionId，普通问答为 conversationId），可为 null
     */
    public static OpenAIChatModel create(
            PlatformProperties properties, String modelName, Double temperature, boolean stream,
            String sessionId) {
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED);
        }
        String effectiveModel =
                modelName == null || modelName.isBlank()
                        ? properties.getLlmModel()
                        : modelName.strip();

        // 仅注入 x-session-id（Authorization 由 SDK 通过 apiKey 自动生成，不可覆盖）
        Map<String, String> headers = new LinkedHashMap<>();
        if (sessionId != null && !sessionId.isBlank()) {
            headers.put("x-session-id", properties.getLlmApiKey() + "-" + sessionId);
        }

        GenerateOptions.Builder optionsBuilder =
                GenerateOptions.builder().temperature(temperature).stream(stream);
        if (properties.getLlmSeed() != null) {
            optionsBuilder.seed(properties.getLlmSeed());
        }
        if (!headers.isEmpty()) {
            optionsBuilder.additionalHeaders(headers);
        }

        return OpenAIChatModel.builder()
                .apiKey(properties.getLlmApiKey())
                .baseUrl(properties.getLlmBaseUrl())
                .modelName(effectiveModel)
                .formatter(new OpenAIChatFormatter())
                .httpTransport(SHARED_HTTP_TRANSPORT)
                .stream(stream)
                .generateOptions(optionsBuilder.build())
                .build();
    }
}
