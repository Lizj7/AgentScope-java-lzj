package com.agentscope.platform.dto;

import com.agentscope.platform.common.constant.ValidationLimits;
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
            @NotBlank(message = "不能为空") String agentId,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_AGENT_INPUT_LENGTH, message = "长度超出允许范围")
                    String inputText,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName) {

        /** 创建业务对象并返回处理结果。 */
        public SessionCreateRequest(String agentId, String inputText) {
            this(agentId, inputText, null);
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
