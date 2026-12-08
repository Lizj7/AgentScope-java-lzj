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

    /** 重命名会话请求。 */
    public record RenameConversationRequest(
            @NotBlank(message = "标题不能为空")
                    @Size(max = 120, message = "标题长度不能超过120字符")
                    String title) {}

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
            // 阅读状态：0-已读，1-有未读任务完成/待处理提醒
            Integer readStatus,
            // 是否近一周数据：updatedAt 在最近 7 天内为 true
            Boolean recentWeek,
            // 是否已归档
            Boolean archived,
            // 归档时间格式化串
            String archivedAtStr,
            // 是否有跑完未看的结果提醒（readStatus == 1）
            Boolean hasUnreadResult,
            // 当前会话后台运行中的子任务数
            Integer runningTaskCount,
            // 当前会话排队中的子任务数
            Integer queuedTaskCount,
            // 当前会话等待人工审核的子任务数
            Integer waitingHumanCount) {}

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
            // 本轮消息派发的全部子任务（主子智能体架构支持单轮多任务并发；历史单任务消息自动兼容填充单元素列表）
            List<AgentSessionView> tasks,
            // 图片文件路径（仅 user 角色可能有值，来自 jng_aigc_image_parse_log.file_path 回填）。
            String filePath) {}

    /** 对话内子任务看板摘要视图（用于 Claw 状态栏与前端多任务轮询）。 */
    public record ConversationTaskBoardView(
            String conversationId,
            int runningCount,
            int queuedCount,
            int waitingHumanCount,
            int succeededCount,
            int failedCount,
            List<ConversationTaskItemView> tasks) {}

    /** 对话内单条子任务摘要（携带实时排队位次与关联产物）。 */
    public record ConversationTaskItemView(
            String sessionId,
            String chatMessageId,
            String agentId,
            String agentName,
            String title,
            String status,
            String currentStage,
            int queuePosition,
            int dispatchSeq,
            String startedAtStr,
            String finishedAtStr,
            String createdAtStr,
            AgentSessionView detail,
            List<TaskArtifactView> artifacts) {}

    /** 任务或主智能体归档产物视图。 */
    public record TaskArtifactView(
            String id,
            String conversationId,
            String sessionId,
            String artifactType,
            String fileName,
            String mimeType,
            long fileSize,
            String fileAssetId,
            String summaryText,
            String createdAtStr) {}

    /** 移动端工作区产物 Base64 预览视图（兼容 JSON 转发通道及后续文档中台预览）。 */
    public record MobileWorkspaceFileView(
            String target,
            String fileName,
            String mediaType,
            long sizeBytes,
            String base64,
            String dataUrl,
            String textContent) {}
}
