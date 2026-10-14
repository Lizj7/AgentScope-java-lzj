package com.agentscope.platform.dto;

import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.common.constant.ValidationLimits;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** SkillRequests 类型，封装当前模块的数据与行为。 */
public final class SkillRequests {

    /** 创建业务对象并返回处理结果。 */
    private SkillRequests() {}

    /** SkillCreateRequest 类型，封装当前模块的数据与行为。 */
    public record SkillCreateRequest(
            @NotBlank(message = "不能为空")
                    @Size(min = 2, max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    @Pattern(regexp = "[a-z0-9][a-z0-9_-]*", message = "格式不正确")
                    String name,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DISPLAY_NAME_LENGTH, message = "长度超出允许范围")
                    String displayName,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                    String description,
            @Pattern(regexp = "orchestrator|capability", message = "格式不正确") String skillType,
            @NotBlank(message = "不能为空") String markdown,
            boolean publish,
            List<String> mcpServerIds) {

        /** 创建业务对象并返回处理结果。 */
        public SkillCreateRequest {
            skillType = skillType == null ? SkillTypes.CAPABILITY : skillType;
            mcpServerIds = mcpServerIds == null ? List.of() : List.copyOf(mcpServerIds);
        }
    }

    /** SkillVersionCreateRequest 类型，封装当前模块的数据与行为。 */
    public record SkillVersionCreateRequest(
            @NotBlank(message = "不能为空") String markdown,
            @Size(max = ValidationLimits.MAX_CHANGE_NOTE_LENGTH, message = "长度超出允许范围")
                    String changeNote,
            boolean publish,
            List<String> mcpServerIds) {

        /** 创建业务对象并返回处理结果。 */
        public SkillVersionCreateRequest {
            changeNote = changeNote == null ? "" : changeNote;
            mcpServerIds = mcpServerIds == null ? null : List.copyOf(mcpServerIds);
        }
    }
}
