package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** RuntimeRequests 类型，封装当前模块的数据与行为。 */
public final class RuntimeRequests {

    /** 创建业务对象并返回处理结果。 */
    private RuntimeRequests() {}

    /** SessionCreateRequest 类型，封装当前模块的数据与行为。 */
    public record SessionCreateRequest(
            @NotBlank(message = "不能为空") @JsonAlias("agent_id") String agentId,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_AGENT_INPUT_LENGTH, message = "长度超出允许范围")
                    @JsonAlias("input_text") String inputText,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    @JsonAlias("model_name") String modelName,
            // 用户原始输入，用于独立建会话准入和任务标题；为空时回退用 inputText
            @Size(max = ValidationLimits.MAX_AGENT_INPUT_LENGTH, message = "长度超出允许范围")
                    @JsonAlias("raw_input_text") String rawInputText,
            @JsonAlias("conversation_id") String conversationId) {

        /** 创建业务对象并返回处理结果。 */
        public SessionCreateRequest(String agentId, String inputText) {
            this(agentId, inputText, null, null, null);
        }

        /** 创建业务对象并返回处理结果。 */
        public SessionCreateRequest(String agentId, String inputText, String modelName) {
            this(agentId, inputText, modelName, null, null);
        }
    }

    /** RunCreateRequest 类型，封装当前模块的数据与行为。 */
    public record RunCreateRequest(
            @NotBlank(message = "不能为空") String agentId,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_AGENT_INPUT_LENGTH, message = "长度超出允许范围")
                    String inputText) {}

    /** HumanInteractionResponse 类型，封装当前模块的数据与行为。 */
    public record HumanInteractionResponse(@NotNull(message = "不能为空") JsonNode response) {}
}
