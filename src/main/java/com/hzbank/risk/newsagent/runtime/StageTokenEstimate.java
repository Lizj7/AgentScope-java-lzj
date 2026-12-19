package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.extensions.model.openai.dto.OpenAIRequest;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;

/** 对本轮 OpenAI 消息和函数定义估算输入量。只序列化模型可见部分，不计 SDK 的历史状态或请求头。 */
record StageTokenEstimate(long tokens, long toolTokens) {

    private static final ObjectWriter WRITER = new ObjectMapper()
            .setSerializationInclusion(JsonInclude.Include.NON_NULL).writer();

    /** 复用网关格式化器，避免同时计算工具调用的 input 与原始 arguments。 */
    static StageTokenEstimate measure(ReasoningInput input) {
        var formatter = new OpenAIChatFormatter();
        var request = new OpenAIRequest();
        if (input.tools() != null && !input.tools().isEmpty()) {
            formatter.applyTools(request, input.tools());
        }
        long schemas = estimate(request.getTools());
        long messages = 3;
        for (var message : formatter.format(input.messages())) {
            messages += 4 + estimate(message);
        }
        var options = input.options();
        if (options != null) {
            messages += estimate(options.getResponseFormat()) + estimate(options.getToolChoice());
        }
        return new StageTokenEstimate(messages + schemas, schemas);
    }

    /** 以 UTF-8 每 3 字节约 1 token 估算中文和混合代码，逐项向上取整。 */
    private static long estimate(Object value) {
        if (value == null) {
            return 0;
        }
        try {
            return (WRITER.writeValueAsBytes(value).length + 2L) / 3;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot estimate model context size");
        }
    }
}
