package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** ChatDtos 类型，封装当前模块的数据与行为。 */
public final class ChatDtos {

    /** 创建业务对象并返回处理结果。 */
    private ChatDtos() {}

    /** CreateConversationRequest 类型，封装当前模块的数据与行为。 */
    public record CreateConversationRequest(
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName) {}

    /** ChatMessageRequest 类型，封装当前模块的数据与行为。 */
    public record ChatMessageRequest(
            @NotBlank(message = "不能为空")
                    @Size(max = ValidationLimits.UUID_LENGTH, message = "长度超出允许范围")
                    String requestId,
            @NotBlank(message = "不能为空")
                    @Size(max = ChatLimits.MAX_MESSAGE_CHARACTERS, message = "长度超出允许范围")
                    String content,
            @Size(max = ValidationLimits.UUID_LENGTH, message = "长度超出允许范围") String agentId,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName,
            // 联网开关：仅作用于普通问答（无 agentId）。null/false 走原纯 LLM 路径；true 时先做百度千帆检索增强。
            Boolean webSearchEnabled,
            // 图片文件路径（可选）。非空时 controller 层先做图像识别，用识别结果替换 content 后走意图识别路由。
            String filePath) {}

    /** ConversationView 类型，封装当前模块的数据与行为。 */
    public record ConversationView(
            String id,
            String title,
            String modelName,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String createdAtStr,
            String updatedAtStr,
            List<ChatMessageView> messages,
            // 阅读状态：0-已读，1-未读
            Integer readStatus,
            // 是否近一周数据：updatedAt 在最近 7 天内为 true
            Boolean recentWeek) {}

    /** ChatMessageView 类型，封装当前模块的数据与行为。 */
    public record ChatMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            String requestId,
            String agentId,
            String taskSessionId,
            String modelName,
            String status,
            String errorMessage,
            LocalDateTime createdAt,
            String createdAtStr,
            AgentSessionView task,
            // 图片文件路径（仅 user 角色可能有值，来自 jng_aigc_image_parse_log.file_path 回填）。
            String filePath) {}
}
