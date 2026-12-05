package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.common.platform.constant.McpTransports;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/** McpServerInput 类型，封装当前模块的数据与行为。 */
public record McpServerInput(
        @NotBlank(message = "不能为空")
                @Size(min = 2, max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                @Pattern(regexp = "[a-z0-9][a-z0-9_-]*", message = "格式不正确")
                String name,
        @NotBlank(message = "不能为空")
                @Size(max = ValidationLimits.MAX_DISPLAY_NAME_LENGTH, message = "长度超出允许范围")
                String displayName,
        @Size(max = ValidationLimits.MAX_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                String description,
        String transport,
        @Size(max = ValidationLimits.MAX_COMMAND_LENGTH, message = "长度超出允许范围") String command,
        List<String> argsJson,
        @Size(max = ValidationLimits.MAX_URL_LENGTH, message = "长度超出允许范围") String url,
        @Size(max = ValidationLimits.MAX_COMMAND_LENGTH, message = "长度超出允许范围") String cwd,
        Map<String, String> envRefsJson,
        Map<String, String> headerEnvRefsJson,
        List<String> toolAllowlistJson,
        @DecimalMin("1.0") @DecimalMax("300.0") Double executionTimeout,
        String status) {

    /** 创建业务对象并返回处理结果。 */
    public McpServerInput {
        description = description == null ? "" : description;
        transport = transport == null ? McpTransports.STDIO : transport;
        argsJson = argsJson == null ? List.of() : List.copyOf(argsJson);
        envRefsJson = envRefsJson == null ? Map.of() : Map.copyOf(envRefsJson);
        headerEnvRefsJson = headerEnvRefsJson == null ? Map.of() : Map.copyOf(headerEnvRefsJson);
        toolAllowlistJson = toolAllowlistJson == null ? List.of() : List.copyOf(toolAllowlistJson);
        executionTimeout =
                executionTimeout == null
                        ? RuntimeLimits.DEFAULT_TOOL_TIMEOUT_SECONDS
                        : executionTimeout;
        status = status == null ? RecordStatus.ACTIVE : status;
    }
}
