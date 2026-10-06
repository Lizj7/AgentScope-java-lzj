package com.agentscope.platform.chat;

import com.agentscope.platform.config.OpenAIModelFactory;
import com.agentscope.platform.config.PlatformProperties;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.GenerateOptions;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class GeneralChatModel implements ChatModel {

    private final PlatformProperties properties;

    public GeneralChatModel(PlatformProperties properties) {
        this.properties = properties;
    }

    @Override
    public String generate(String modelName, List<Msg> messages) {
        return call(modelName, messages, false, delta -> { });
    }

    @Override
    public String stream(String modelName, List<Msg> messages, Consumer<String> onDelta) {
        return call(modelName, messages, true, onDelta);
    }

    private String call(String modelName, List<Msg> messages, boolean streaming, Consumer<String> onDelta) {
        StringBuilder output = new StringBuilder();
        OpenAIModelFactory.create(properties, modelName, 0.5, streaming)
                .stream(messages, List.of(), GenerateOptions.builder().temperature(0.5).stream(streaming).build())
                .timeout(Duration.ofSeconds(90))
                .doOnNext(response -> response.getContent().stream()
                        .filter(TextBlock.class::isInstance).map(TextBlock.class::cast)
                        .forEach(block -> {
                            String text = block.getText();
                            if (text != null && !text.isEmpty()) {
                                output.append(text);
                                onDelta.accept(text);
                            }
                        }))
                .blockLast(Duration.ofSeconds(100));
        if (output.toString().isBlank()) {
            throw new IllegalStateException("模型未返回文本，请重试。");
        }
        return output.toString();
    }
}
