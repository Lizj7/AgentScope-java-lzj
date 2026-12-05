package com.hzbank.risk.newsagent.service.chat;

import io.agentscope.core.message.Msg;

import java.util.List;
import java.util.function.Consumer;

/** ChatModel 类型，封装当前模块的数据与行为。 */
public interface ChatModel {

    /** 处理 generate 对应的业务逻辑。 */
    String generate(String modelName, List<Msg> messages);

    /** 处理 stream 对应的业务逻辑。 */
    default String stream(String modelName, List<Msg> messages, Consumer<String> onDelta) {
        String output = generate(modelName, messages);
        onDelta.accept(output);
        return output;
    }
}
