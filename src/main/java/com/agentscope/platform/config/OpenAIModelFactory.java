package com.agentscope.platform.config;

import com.agentscope.platform.common.constant.ErrorMessages;

import io.agentscope.core.model.GenerateOptions;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;

/** Shared gateway configuration for Agent runs and the SKILL builder. */
public final class OpenAIModelFactory {

    /** 创建业务对象并返回处理结果。 */
    private OpenAIModelFactory() {}

    /** 创建业务对象并返回处理结果。 */
    public static OpenAIChatModel create(
            PlatformProperties properties, String modelName, Double temperature, boolean stream) {
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED);
        }
        String effectiveModel =
                modelName == null || modelName.isBlank()
                        ? properties.getLlmModel()
                        : modelName.strip();
        return OpenAIChatModel.builder()
                .apiKey(properties.getLlmApiKey())
                .baseUrl(properties.getLlmBaseUrl())
                .modelName(effectiveModel)
                .formatter(new OpenAIChatFormatter())
                .stream(stream)
                .generateOptions(
                        GenerateOptions.builder().temperature(temperature).stream(stream).build())
                .build();
    }
}
