package com.agentscope.platform.chat;

import io.agentscope.core.message.Msg;
import java.util.List;
import java.util.function.Consumer;

public interface ChatModel {

    String generate(String modelName, List<Msg> messages);

    default String stream(String modelName, List<Msg> messages, Consumer<String> onDelta) {
        String output = generate(modelName, messages);
        onDelta.accept(output);
        return output;
    }
}
