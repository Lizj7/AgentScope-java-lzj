package com.agentscope.platform.config;

import io.agentscope.core.model.GenerateOptions;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;

/** Shared gateway configuration for Agent runs and the SKILL builder. */
public final class OpenAIModelFactory {

    private OpenAIModelFactory() {
    }

    public static OpenAIChatModel create(
            PlatformProperties properties, String modelName, Double temperature, boolean stream) {
        if (!properties.isModelConfigured()) {
            throw new IllegalStateException("LLM_API_KEY (or legacy DEEPSEEK_API_KEY) is not configured");
        }
        String effectiveModel = modelName == null || modelName.isBlank() ? properties.getLlmModel() : modelName.strip();
        return OpenAIChatModel.builder()
                .apiKey(properties.getLlmApiKey())
                .baseUrl(properties.getLlmBaseUrl())
                .modelName(effectiveModel)
                .formatter(new OpenAIChatFormatter())
                .stream(stream)
                .generateOptions(GenerateOptions.builder().temperature(temperature).stream(stream).build())
                .build();
    }
}
