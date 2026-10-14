package com.agentscope.platform.chat;


import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.persistence.repository.ChatRepository.Message;

import io.agentscope.core.message.Msg;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class ChatContextAssemblerTest {

    @Test
    void compactsOldHistoryAndReusesSummaryWhileKeepingRecentMessages() {
        List<List<Msg>> calls = new ArrayList<>();
        ChatContextAssembler assembler =
                new ChatContextAssembler(
                        (model, messages) -> {
                            calls.add(messages);
                            return "用户叫小李，正在关注银行风险。";
                        });
        List<Message> history =
                List.of(
                        message(1, "我叫小李。" + "早期话题".repeat(3000)),
                        message(2, "旧回复".repeat(2500)),
                        message(3, "近期消息"));
        var context = assembler.assemble("test", null, 0, history, "当前问题");
        assertThat(calls).hasSize(2);
        assertThat(context.summaryThrough()).isEqualTo(1);
        assertThat(context.messages().stream().map(Msg::getTextContent))
                .contains("以下是较早对话的参考摘要：\n用户叫小李，正在关注银行风险。", "近期消息", "当前问题");
        assembler.assemble("test", context.summary(), context.summaryThrough(), history, "继续聊");
        assertThat(calls).hasSize(2);
    }

    @Test
    void failedMessagesAreExcludedFromMemory() {
        ChatContextAssembler assembler = new ChatContextAssembler((model, messages) -> "summary");
        Message failed =
                new Message(
                        "failed", 1, "user", "未成功的消息", "request", null, null, "test", "failed",
                        "error", null);
        assertThat(
                        assembler
                                .assemble("test", null, 0, List.of(failed), "当前问题")
                                .messages()
                                .stream()
                                .map(Msg::getTextContent))
                .doesNotContain("未成功的消息");
    }

    private Message message(int sequence, String text) {
        return new Message(
                "m" + sequence,
                sequence,
                sequence == 2 ? "assistant" : "user",
                text,
                "request",
                null,
                null,
                "test",
                "succeeded",
                null,
                null);
    }
}
