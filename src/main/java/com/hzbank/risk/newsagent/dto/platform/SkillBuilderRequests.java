package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ResourceLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** SkillBuilderRequests 类型，封装当前模块的数据与行为。 */
public final class SkillBuilderRequests {

    /** 创建业务对象并返回处理结果。 */
    private SkillBuilderRequests() {}

    /** SkillBuilderCreateRequest 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderCreateRequest(
            @NotBlank(message = "不能为空")
                    @Size(max = ResourceLimits.MAX_BUILDER_MESSAGE_CHARACTERS, message = "长度超出允许范围")
                    String initialMessage) {}

    /** SkillBuilderMessageRequest 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderMessageRequest(
            @NotBlank(message = "不能为空")
                    @Size(max = ResourceLimits.MAX_BUILDER_MESSAGE_CHARACTERS, message = "长度超出允许范围")
                    String content) {}

    /** SkillBuilderDraftRequest 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderDraftRequest(
            @NotBlank(message = "不能为空")
                    @Size(min = 2, max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    @Pattern(regexp = "[a-z0-9][a-z0-9-]*", message = "格式不正确")
                    String suggestedName,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DISPLAY_NAME_LENGTH, message = "长度超出允许范围")
                    String suggestedDisplayName,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                    String suggestedDescription,
            @NotBlank(message = "不能为空")
                    @Pattern(regexp = "orchestrator|capability", message = "格式不正确")
                    String suggestedSkillType,
            @NotBlank(message = "不能为空")
                    @Size(max = ResourceLimits.MAX_MARKDOWN_CHARACTERS, message = "长度超出允许范围")
                    String draftMarkdown) {}

    /** SkillBuilderAssetRequest 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderAssetRequest(
            @NotBlank(message = "不能为空")
                    @Pattern(regexp = "script|reference|asset", message = "格式不正确")
                    String resourceType,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_RESOURCE_PATH_LENGTH, message = "长度超出允许范围")
                    String relativePath,
            @Size(max = ResourceLimits.MAX_TEXT_RESOURCE_BYTES, message = "长度超出允许范围")
                    String content,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_MEDIA_TYPE_LENGTH, message = "长度超出允许范围")
                    String mediaType) {

        /** 创建业务对象并返回处理结果。 */
        public SkillBuilderAssetRequest {
            content = content == null ? "" : content;
            mediaType = mediaType == null ? "text/plain" : mediaType;
        }
    }

    /** SkillBuilderPublishRequest 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderPublishRequest(
            @NotBlank(message = "不能为空")
                    @Size(min = 2, max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    @Pattern(regexp = "[a-z0-9][a-z0-9-]*", message = "格式不正确")
                    String name,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DISPLAY_NAME_LENGTH, message = "长度超出允许范围")
                    String displayName,
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.MAX_DESCRIPTION_LENGTH, message = "长度超出允许范围")
                    String description,
            @NotBlank(message = "不能为空")
                    @Pattern(regexp = "orchestrator|capability", message = "格式不正确")
                    String skillType,
            @NotBlank(message = "不能为空")
                    @Size(max = ResourceLimits.MAX_MARKDOWN_CHARACTERS, message = "长度超出允许范围")
                    String markdown,
            List<String> mcpServerIds,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围")
                    String roleNo) {

        /** 创建业务对象并返回处理结果。 */
        public SkillBuilderPublishRequest {
            mcpServerIds = mcpServerIds == null ? List.of() : List.copyOf(mcpServerIds);
        }
    }
}
