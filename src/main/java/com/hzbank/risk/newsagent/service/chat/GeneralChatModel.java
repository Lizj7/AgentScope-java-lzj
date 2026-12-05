package com.hzbank.risk.newsagent.service.chat;

import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.util.LlmSessionContext;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.GenerateOptions;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * 轻量级 LLM 文本调用封装：当前仍供 {@code TitleGenerateService}（标题提炼）与
 * {@code IntentRecognitionService}（意图识别）同步调用 {@link #generate}；
 * {@link #stream} 仅作为 [LEGACY-GENERAL-CHAT] 兼容保留，待主子 Agent 架构上线后评估下线。
 */
@Component
@lombok.RequiredArgsConstructor
public class GeneralChatModel implements ChatModel {

    private final PlatformProperties properties;

    /** 同步调用模型生成完整文本回复（供标题提炼、意图识别等轻量任务使用）。 */
    @Override
    public String generate(String modelName, List<Msg> messages) {
        return invokeModel(modelName, messages, false, delta -> {});
    }

    /** [LEGACY-GENERAL-CHAT] 流式调用模型并通过回调逐段输出文本。 */
    @Override
    public String stream(String modelName, List<Msg> messages, Consumer<String> onDelta) {
        return invokeModel(modelName, messages, true, onDelta);
    }

    /** 底层统一模型调用入口，按 streaming 标志切换同步/流式并透传 x-session-id。 */
    private String invokeModel(
            String modelName, List<Msg> messages, boolean streaming, Consumer<String> onDelta) {
        StringBuilder output = new StringBuilder();
        // 从 ThreadLocal 读取当前会话 ID，注入 x-session-id 请求头
        String sessionId = LlmSessionContext.get();
        OpenAIModelFactory.create(properties, modelName, ChatLimits.DEFAULT_TEMPERATURE, streaming, sessionId)
                .stream(
                        messages,
                        List.of(),
                        GenerateOptions.builder()
                                .temperature(ChatLimits.DEFAULT_TEMPERATURE)
                                .stream(streaming)
                                .build())
                .timeout(Duration.ofSeconds(ChatLimits.MODEL_STREAM_TIMEOUT_SECONDS))
                .doOnNext(
                        response ->
                                response.getContent().stream()
                                        .filter(TextBlock.class::isInstance)
                                        .map(TextBlock.class::cast)
                                        .forEach(
                                                block -> {
                                                    String text = block.getText();
                                                    if (text != null && !text.isEmpty()) {
                                                        output.append(text);
                                                        onDelta.accept(text);
                                                    }
                                                }))
                .blockLast(Duration.ofSeconds(ChatLimits.MODEL_COMPLETION_TIMEOUT_SECONDS));
        if (output.toString().isBlank()) {
            throw new IllegalStateException("模型未返回文本，请重试。");
        }
        return output.toString();
    }
}
