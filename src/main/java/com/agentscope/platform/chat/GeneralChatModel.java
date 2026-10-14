package com.agentscope.platform.chat;

import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.config.OpenAIModelFactory;
import com.agentscope.platform.config.PlatformProperties;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.GenerateOptions;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/** GeneralChatModel 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class GeneralChatModel implements ChatModel {

    private final PlatformProperties properties;

    /** 处理 generate 对应的业务逻辑。 */
    @Override
    public String generate(String modelName, List<Msg> messages) {
        return call(modelName, messages, false, delta -> {});
    }

    /** 处理 stream 对应的业务逻辑。 */
    @Override
    public String stream(String modelName, List<Msg> messages, Consumer<String> onDelta) {
        return call(modelName, messages, true, onDelta);
    }

    /** 处理 call 对应的业务逻辑。 */
    private String call(
            String modelName, List<Msg> messages, boolean streaming, Consumer<String> onDelta) {
        StringBuilder output = new StringBuilder();
        OpenAIModelFactory.create(properties, modelName, ChatLimits.DEFAULT_TEMPERATURE, streaming)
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
