package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** AgentRequests 类型，封装当前模块的数据与行为。 */
public final class AgentRequests {

    /** 创建业务对象并返回处理结果。 */
    private AgentRequests() {}

    /** AgentConfigurationInput 类型，封装当前模块的数据与行为。 */
    public interface AgentConfigurationInput {

        /** 处理 name 对应的业务逻辑。 */
        String name();

        /** 处理 description 对应的业务逻辑。 */
        String description();

        /** 处理 systemPrompt 对应的业务逻辑。 */
        String systemPrompt();

        /** 处理 modelName 对应的业务逻辑。 */
        String modelName();

        /** 处理 temperature 对应的业务逻辑。 */
        Double temperature();

        /** 处理 maxIterations 对应的业务逻辑。 */
        Integer maxIterations();

        /** 处理 orchestratorSkillVersionId 对应的业务逻辑。 */
        String orchestratorSkillVersionId();

        /** 处理 capabilitySkillVersionIds 对应的业务逻辑。 */
        List<String> capabilitySkillVersionIds();

        /** 处理 mcpServerIds 对应的业务逻辑。 */
        List<String> mcpServerIds();
    }

    /** AgentCreateRequest 类型，封装当前模块的数据与行为。 */
    public record AgentCreateRequest(
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    String name,
            @Size(max = ValidationLimits.MAX_SHORT_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                    String description,
            @NotBlank(message = "不能为空") String systemPrompt,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName,
            @DecimalMin("0.0") @DecimalMax("2.0") Double temperature,
            @Min(value = 1, message = "数值小于允许的最小值")
                    @Max(value = RuntimeLimits.MAX_AGENT_ITERATIONS, message = "数值超过允许的最大值")
                    Integer maxIterations,
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> skillVersionIds,
            List<String> mcpServerIds,
            /** 创建该 AGENT 的角色编号，由前端传入；operNo 由登录上下文提供，不需前端传。 */
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    String roleNo)
            implements AgentConfigurationInput {

        /** 创建业务对象并返回处理结果。 */
        public AgentCreateRequest {
            description = description == null ? "" : description;
            modelName = modelName == null ? "" : modelName.strip();
            maxIterations =
                    maxIterations == null ? RuntimeLimits.DEFAULT_AGENT_ITERATIONS : maxIterations;
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            skillVersionIds = immutable(skillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }

        /** 处理 effectiveCapabilitySkillVersionIds 对应的业务逻辑。 */
        public List<String> effectiveCapabilitySkillVersionIds() {
            return capabilitySkillVersionIds.isEmpty()
                    ? skillVersionIds
                    : capabilitySkillVersionIds;
        }
    }

    /** AgentUpdateRequest 类型，封装当前模块的数据与行为。 */
    public record AgentUpdateRequest(
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    String name,
            @Size(max = ValidationLimits.MAX_SHORT_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                    String description,
            @NotBlank(message = "不能为空") String systemPrompt,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName,
            @DecimalMin("0.0") @DecimalMax("2.0") Double temperature,
            @Min(value = 1, message = "数值小于允许的最小值")
                    @Max(value = RuntimeLimits.MAX_AGENT_ITERATIONS, message = "数值超过允许的最大值")
                    Integer maxIterations,
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> mcpServerIds)
            implements AgentConfigurationInput {

        /** 创建业务对象并返回处理结果。 */
        public AgentUpdateRequest {
            description = description == null ? "" : description;
            modelName = modelName == null ? "" : modelName.strip();
            maxIterations =
                    maxIterations == null ? RuntimeLimits.DEFAULT_AGENT_ITERATIONS : maxIterations;
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }
    }

    /** AgentBindingUpdateRequest 类型，封装当前模块的数据与行为。 */
    public record AgentBindingUpdateRequest(
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> mcpServerIds) {

        /** 创建业务对象并返回处理结果。 */
        public AgentBindingUpdateRequest {
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }
    }

    /** 处理 immutable 对应的业务逻辑。 */
    private static List<String> immutable(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
