package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.entity.platform.JngChatConversationEntity;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.util.IdGenerator;

import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天会话与消息持久层仓储：简单单表读写统一使用 MyBatis-Plus Wrapper，
 * 含悲观行锁（FOR UPDATE）或条件 CASE 的更新委托 XML 强类型参数方法执行。
 */
@Repository
@lombok.RequiredArgsConstructor
@Slf4j
public class ChatRepository {

    private static final String DEFAULT_CONVERSATION_TITLE = "新对话";

    private final JngChatConversationMapper jngChatConversationMapper;

    private final JngChatMessageMapper jngChatMessageMapper;

    /** 创建新对话会话记录（默认已读 read_status=0、未归档 is_archived=0）。 */
    public String createConversation(String model, String operNo, String nodeNo) {
        String id = IdGenerator.conversationId();
        LocalDateTime now = now();
        JngChatConversationEntity entity = new JngChatConversationEntity();
        entity.setId(id);
        entity.setTitle(DEFAULT_CONVERSATION_TITLE);
        entity.setModelName(model);
        entity.setOperNo(operNo);
        entity.setNodeNo(nodeNo);
        entity.setReadStatus(0);
        entity.setIsArchived(0);
        entity.setLastViewedAt(now);
        jngChatConversationMapper.insert(entity);
        log.info("问答创建并返回id:{}", id);
        return id;
    }

    /** 查询当前操作员的会话列表（按归档状态与标题关键词过滤，严格按修改时间 updated_at 降序，最多返回 100 条）。 */
    public List<ChatConversation> list(String operNo, boolean archived, String keyword) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();
        LambdaQueryWrapper<JngChatConversationEntity> wrapper =
                new LambdaQueryWrapper<JngChatConversationEntity>()
                        .eq(
                                operNo != null && !operNo.isBlank(),
                                JngChatConversationEntity::getOperNo,
                                operNo)
                        .eq(JngChatConversationEntity::getIsArchived, archived ? 1 : 0)
                        .like(!trimmedKeyword.isEmpty(), JngChatConversationEntity::getTitle, trimmedKeyword)
                        .orderByDesc(JngChatConversationEntity::getUpdatedAt)
                        .orderByDesc(JngChatConversationEntity::getId)
                        .last("LIMIT 100");
        return jngChatConversationMapper.selectList(wrapper).stream()
                .map(this::toConversation)
                .toList();
    }

    /** 兼容旧调用：查询未归档的会话列表。 */
    public List<ChatConversation> list(String operNo) {
        return list(operNo, false, null);
    }

    /** 标记指定会话为已读并更新最后查看时间（不改动 updated_at，避免浏览历史时打乱列表排序）。 */
    public void markRead(String id, String operNo) {
        jngChatConversationMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getReadStatus, 0)
                        .set(JngChatConversationEntity::getLastViewedAt, now())
                        .eq(JngChatConversationEntity::getId, id)
                        .eq(
                                operNo != null && !operNo.isBlank(),
                                JngChatConversationEntity::getOperNo,
                                operNo));
    }

    /** 后台子任务完成/失败/进入待确认时点亮未读提醒并刷新 updated_at，使该会话自动浮到列表顶部。 */
    public void markUnreadCompletion(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        jngChatConversationMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getReadStatus, 1)
                        .set(JngChatConversationEntity::getUpdatedAt, now())
                        .eq(JngChatConversationEntity::getId, id));
    }

    /** 归档或取消归档指定会话（校验操作员归属）。 */
    public void setArchived(String id, String operNo, boolean archived) {
        findUser(id, operNo);
        LocalDateTime now = now();
        LambdaUpdateWrapper<JngChatConversationEntity> wrapper =
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getIsArchived, archived ? 1 : 0)
                        .set(JngChatConversationEntity::getArchivedAt, archived ? now : null)
                        .set(JngChatConversationEntity::getReadStatus, 0)
                        .eq(JngChatConversationEntity::getId, id)
                        .eq(
                                operNo != null && !operNo.isBlank(),
                                JngChatConversationEntity::getOperNo,
                                operNo);
        if (!archived) {
            wrapper.set(JngChatConversationEntity::getUpdatedAt, now);
        }
        jngChatConversationMapper.update(null, wrapper);
    }

    /** 重命名会话标题并刷新修改时间（校验操作员归属）。 */
    public void renameConversation(String id, String operNo, String title) {
        findUser(id, operNo);
        jngChatConversationMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getTitle, title)
                        .set(JngChatConversationEntity::getUpdatedAt, now())
                        .eq(JngChatConversationEntity::getId, id)
                        .eq(
                                operNo != null && !operNo.isBlank(),
                                JngChatConversationEntity::getOperNo,
                                operNo));
    }

    /** 用户可见查询（带 operNo 过滤），用于详情接口防越权。 */
    public ChatConversation findUser(String id, String operNo) {
        LambdaQueryWrapper<JngChatConversationEntity> wrapper =
                new LambdaQueryWrapper<JngChatConversationEntity>()
                        .eq(JngChatConversationEntity::getId, id)
                        .eq(
                                operNo != null && !operNo.isBlank(),
                                JngChatConversationEntity::getOperNo,
                                operNo);
        JngChatConversationEntity entity = jngChatConversationMapper.selectOne(wrapper);
        if (entity == null) {
            throw new ResourceNotFoundException(ErrorMessages.CHAT_CONVERSATION_NOT_FOUND);
        }
        return toConversation(entity);
    }

    /** 内部流程查询（不带 operNo 过滤，支持 FOR UPDATE 悲观行锁）。 */
    public ChatConversation findInternal(String id, boolean lock) {
        List<JngChatConversationEntity> rows =
                lock
                        ? jngChatConversationMapper.findConversation(id, null, true)
                        : jngChatConversationMapper.selectList(
                                new LambdaQueryWrapper<JngChatConversationEntity>()
                                        .eq(JngChatConversationEntity::getId, id));
        return rows.stream()
                .findFirst()
                .map(this::toConversation)
                .orElseThrow(
                        () ->
                                new ResourceNotFoundException(
                                        ErrorMessages.CHAT_CONVERSATION_NOT_FOUND));
    }

    /** 按会话 ID 顺序查询全部对话消息。 */
    public List<Message> listChatMsgByConversationId(String id) {
        return jngChatMessageMapper
                .selectList(
                        new LambdaQueryWrapper<JngChatMessageEntity>()
                                .eq(JngChatMessageEntity::getConversationId, id)
                                .orderByAsc(JngChatMessageEntity::getSequenceNo))
                .stream()
                .map(
                        rs ->
                                new Message(
                                        rs.getId(),
                                        rs.getSequenceNo(),
                                        rs.getRole(),
                                        rs.getContent(),
                                        rs.getRequestId(),
                                        rs.getAgentId(),
                                        rs.getTaskSessionId(),
                                        rs.getModelName(),
                                        rs.getStatus(),
                                        rs.getErrorMessage(),
                                        rs.getCreatedAt()))
                .toList();
    }

    /** 查询会话下最新一条关联了智能体任务的 taskSessionId。 */
    public String findLatestTaskSessionId(String conversationId) {
        JngChatMessageEntity entity =
                jngChatMessageMapper.selectOne(
                        new LambdaQueryWrapper<JngChatMessageEntity>()
                                .select(JngChatMessageEntity::getTaskSessionId)
                                .eq(JngChatMessageEntity::getConversationId, conversationId)
                                .isNotNull(JngChatMessageEntity::getTaskSessionId)
                                .orderByDesc(JngChatMessageEntity::getSequenceNo)
                                .last("LIMIT 1"));
        return entity == null ? null : entity.getTaskSessionId();
    }

    /**
     * 自动过期处理超时的活跃请求：当生成过程卡住超过阈值时标记失败并释放会话占用。
     */
    public void expire(ChatConversation conversation) {
        if (conversation.activeRequestId() != null
                && conversation
                        .activeSince()
                        .isBefore(now().minusMinutes(ChatLimits.ACTIVE_REQUEST_EXPIRY_MINUTES))) {
            fail(conversation.id(), conversation.activeRequestId(), "回复生成已中断，请重试此消息。");
        }
    }

    /** 校验当前会话空闲，若仍有进行中的生成请求则抛出 409 冲突。 */
    public void requireIdle(ChatConversation conversation) {
        if (conversation.activeRequestId() != null) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "当前对话正在生成回复，请等待完成。");
        }
    }

    /** 会话行已加锁。短事务预占外调窗口，避免并发重放重复上传或写意图日志。 */
    public void claimPreparation(String id, String preparationId) {
        jngChatConversationMapper.update(null, new LambdaUpdateWrapper<JngChatConversationEntity>()
                .eq(JngChatConversationEntity::getId, id)
                .set(JngChatConversationEntity::getActiveRequestId, preparationId)
                .set(JngChatConversationEntity::getActiveSince, now()));
    }

    /** 开始消息事务前核对预占仍归本次处理，超时释放后的旧请求不得继续。 */
    public void requirePreparation(ChatConversation conversation, String preparationId) {
        if (preparationId == null) {
            requireIdle(conversation);
        } else if (!preparationId.equals(conversation.activeRequestId())) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期，请刷新对话。");
        }
    }

    /** 预处理失败或查询短路时，只释放自己的临时占用，不能覆盖已开始的正式轮次。 */
    public void releasePreparation(String id, String preparationId) {
        jngChatConversationMapper.update(null, new LambdaUpdateWrapper<JngChatConversationEntity>()
                .eq(JngChatConversationEntity::getId, id)
                .eq(JngChatConversationEntity::getActiveRequestId, preparationId)
                .set(JngChatConversationEntity::getActiveRequestId, null)
                .set(JngChatConversationEntity::getActiveSince, null));
    }

    /** 开始本轮对话：写入或重置用户消息并预占会话活跃请求。 */
    public void begin(
            String id, ChatMessageRequest request, String model, boolean retry, String title) {
        if (retry) {
            jngChatMessageMapper.update(
                    null,
                    new LambdaUpdateWrapper<JngChatMessageEntity>()
                            .set(JngChatMessageEntity::getStatus, RecordStatus.PENDING)
                            .set(JngChatMessageEntity::getErrorMessage, null)
                            .eq(JngChatMessageEntity::getConversationId, id)
                            .eq(JngChatMessageEntity::getRequestId, request.requestId())
                            .eq(JngChatMessageEntity::getRole, MessageRoles.USER));
            jngChatMessageMapper.update(
                    null,
                    new LambdaUpdateWrapper<JngChatMessageEntity>()
                            .set(JngChatMessageEntity::getStatus, RecordStatus.PENDING)
                            .set(JngChatMessageEntity::getContent, "")
                            .set(JngChatMessageEntity::getErrorMessage, null)
                            .eq(JngChatMessageEntity::getConversationId, id)
                            .eq(JngChatMessageEntity::getRequestId, request.requestId())
                            .eq(JngChatMessageEntity::getRole, MessageRoles.ASSISTANT));
        } else {
            int sequence =
                    listChatMsgByConversationId(id).stream()
                                    .mapToInt(Message::sequenceNo)
                                    .max()
                                    .orElse(0)
                            + 1;
            insertMessageRow(
                    id,
                    sequence,
                    MessageRoles.USER,
                    request.content(),
                    request,
                    model,
                    RecordStatus.PENDING,
                    null);
        }
        jngChatConversationMapper.reserveConversation(
                id, request.requestId(), model, now(), title);
    }

    /**
     * 主智能体专用轮次预占：写入或重置用户消息，并预先创建一条 PENDING 状态的助手消息占位，
     * 返回该助手消息 ID，供主智能体在 ReAct 循环期间调用 dispatch_subagent 时即时绑定 jng_chat_message_task。
     */
    public String beginWithPendingAssistant(
            String id, ChatMessageRequest request, String model, boolean retry, String title) {
        begin(id, request, model, retry, title);
        JngChatMessageEntity existingAssistant =
                jngChatMessageMapper.selectOne(
                        new LambdaQueryWrapper<JngChatMessageEntity>()
                                .eq(JngChatMessageEntity::getConversationId, id)
                                .eq(JngChatMessageEntity::getRequestId, request.requestId())
                                .eq(JngChatMessageEntity::getRole, MessageRoles.ASSISTANT)
                                .last("LIMIT 1"));
        if (existingAssistant != null) {
            return existingAssistant.getId();
        }
        int sequence =
                listChatMsgByConversationId(id).stream()
                                .mapToInt(Message::sequenceNo)
                                .max()
                                .orElse(0)
                        + 1;
        JngChatMessageEntity assistant = new JngChatMessageEntity();
        String assistantId = IdGenerator.chatMessageId();
        assistant.setId(assistantId);
        assistant.setConversationId(id);
        assistant.setSequenceNo(sequence);
        assistant.setRole(MessageRoles.ASSISTANT);
        assistant.setContent("");
        assistant.setRequestId(request.requestId());
        assistant.setAgentId(null);
        assistant.setTaskSessionId(null);
        assistant.setModelName(model);
        assistant.setStatus(RecordStatus.PENDING);
        jngChatMessageMapper.insert(assistant);
        return assistantId;
    }

    /** 完成本轮对话：保存助手消息、标记用户消息成功并释放会话活跃占用。 */
    public void finish(
            String id,
            ChatMessageRequest request,
            String model,
            String output,
            String summary,
            int summaryThrough,
            String taskId) {
        ChatConversation conversation = findInternal(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期，请刷新对话。");
        }
        int updated =
                jngChatMessageMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngChatMessageEntity>()
                                .set(JngChatMessageEntity::getContent, output)
                                .set(JngChatMessageEntity::getStatus, RecordStatus.SUCCEEDED)
                                .set(JngChatMessageEntity::getErrorMessage, null)
                                .eq(JngChatMessageEntity::getConversationId, id)
                                .eq(JngChatMessageEntity::getRequestId, request.requestId())
                                .eq(JngChatMessageEntity::getRole, MessageRoles.ASSISTANT));
        if (updated == 0) {
            int sequence =
                    listChatMsgByConversationId(id).stream()
                                    .mapToInt(Message::sequenceNo)
                                    .max()
                                    .orElse(0)
                            + 1;
            insertMessageRow(
                    id,
                    sequence,
                    MessageRoles.ASSISTANT,
                    output,
                    request,
                    model,
                    RecordStatus.SUCCEEDED,
                    taskId);
        }
        jngChatMessageMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatMessageEntity>()
                        .set(JngChatMessageEntity::getStatus, RecordStatus.SUCCEEDED)
                        .set(JngChatMessageEntity::getErrorMessage, null)
                        .eq(JngChatMessageEntity::getConversationId, id)
                        .eq(JngChatMessageEntity::getRequestId, request.requestId())
                        .eq(JngChatMessageEntity::getRole, MessageRoles.USER));
        jngChatConversationMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getActiveRequestId, null)
                        .set(JngChatConversationEntity::getActiveSince, null)
                        .set(JngChatConversationEntity::getSummaryText, summary)
                        .set(JngChatConversationEntity::getSummaryThrough, summaryThrough)
                        .set(JngChatConversationEntity::getUpdatedAt, now())
                        .eq(JngChatConversationEntity::getId, id));
    }

    /** 标记活跃请求失败并释放会话占用。 */
    public void fail(String id, String requestId, String error) {
        ChatConversation conversation = findInternal(id, true);
        if (!requestId.equals(conversation.activeRequestId())) {
            return;
        }
        jngChatMessageMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatMessageEntity>()
                        .set(JngChatMessageEntity::getStatus, RecordStatus.FAILED)
                        .set(JngChatMessageEntity::getErrorMessage, error)
                        .eq(JngChatMessageEntity::getConversationId, id)
                        .eq(JngChatMessageEntity::getRequestId, requestId));
        releaseConversationOccupancy(id);
    }

    /** 用户手动停止：标记消息为 stopped 并释放会话占用。 */
    public void stop(String id, String requestId) {
        ChatConversation conversation = findInternal(id, true);
        if (!requestId.equals(conversation.activeRequestId())) {
            return;
        }
        jngChatMessageMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatMessageEntity>()
                        .set(JngChatMessageEntity::getStatus, RecordStatus.FAILED)
                        .set(JngChatMessageEntity::getErrorMessage, "已被手动停止")
                        .eq(JngChatMessageEntity::getConversationId, id)
                        .eq(JngChatMessageEntity::getRequestId, requestId));
        jngChatMessageMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatMessageEntity>()
                        .set(JngChatMessageEntity::getStatus, RecordStatus.STOPPED)
                        .eq(JngChatMessageEntity::getConversationId, id)
                        .eq(JngChatMessageEntity::getRequestId, requestId)
                        .eq(JngChatMessageEntity::getRole, MessageRoles.ASSISTANT));
        releaseConversationOccupancy(id);
    }

    /** 暂存流式生成中的部分文本内容。 */
    public void savePartial(String id, ChatMessageRequest request, String model, String output) {
        ChatConversation conversation = findInternal(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            return;
        }
        int updated =
                jngChatMessageMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngChatMessageEntity>()
                                .set(JngChatMessageEntity::getContent, output)
                                .eq(JngChatMessageEntity::getConversationId, id)
                                .eq(JngChatMessageEntity::getRequestId, request.requestId())
                                .eq(JngChatMessageEntity::getRole, MessageRoles.ASSISTANT)
                                .eq(JngChatMessageEntity::getStatus, RecordStatus.PENDING));
        if (updated == 0) {
            int sequence =
                    listChatMsgByConversationId(id).stream()
                                    .mapToInt(Message::sequenceNo)
                                    .max()
                                    .orElse(0)
                            + 1;
            insertMessageRow(
                    id,
                    sequence,
                    MessageRoles.ASSISTANT,
                    output,
                    request,
                    model,
                    RecordStatus.PENDING,
                    null);
        }
    }

    /** 回写智能体任务最新结果文本，并按需使旧历史摘要失效。 */
    public void updateTaskResult(String id, Message message, String output) {
        if (output.equals(message.content())) {
            return;
        }
        jngChatMessageMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatMessageEntity>()
                        .set(JngChatMessageEntity::getContent, output)
                        .eq(JngChatMessageEntity::getId, message.id()));
        jngChatConversationMapper.invalidateSummary(id, message.sequenceNo());
    }

    /** 根据 agent sessionId 反查所属 conversationId，无关联时返回 null。 */
    public String findConversationIdBySessionId(String sessionId) {
        JngChatMessageEntity entity =
                jngChatMessageMapper.selectOne(
                        new LambdaQueryWrapper<JngChatMessageEntity>()
                                .select(JngChatMessageEntity::getConversationId)
                                .eq(JngChatMessageEntity::getTaskSessionId, sessionId)
                                .last("LIMIT 1"));
        return entity == null ? null : entity.getConversationId();
    }

    /** 释放会话活跃请求占用。 */
    private void releaseConversationOccupancy(String id) {
        jngChatConversationMapper.update(
                null,
                new LambdaUpdateWrapper<JngChatConversationEntity>()
                        .set(JngChatConversationEntity::getActiveRequestId, null)
                        .set(JngChatConversationEntity::getActiveSince, null)
                        .set(JngChatConversationEntity::getUpdatedAt, now())
                        .eq(JngChatConversationEntity::getId, id));
    }

    /** 插入单条对话消息记录。 */
    private void insertMessageRow(
            String id,
            int sequence,
            String role,
            String content,
            ChatMessageRequest request,
            String model,
            String status,
            String taskId) {
        JngChatMessageEntity entity = new JngChatMessageEntity();
        entity.setId(IdGenerator.chatMessageId());
        entity.setConversationId(id);
        entity.setSequenceNo(sequence);
        entity.setRole(role);
        entity.setContent(content);
        entity.setRequestId(request.requestId());
        entity.setAgentId(request.agentId());
        entity.setTaskSessionId(taskId);
        entity.setModelName(model);
        entity.setStatus(status);
        jngChatMessageMapper.insert(entity);
    }

    /** 将实体转换为会话快照领域对象。 */
    private ChatConversation toConversation(JngChatConversationEntity rs) {
        return new ChatConversation(
                rs.getId(),
                rs.getTitle(),
                rs.getModelName(),
                rs.getSummaryText(),
                rs.getSummaryThrough() == null ? 0 : rs.getSummaryThrough(),
                rs.getActiveRequestId(),
                rs.getActiveSince(),
                rs.getCreatedAt(),
                rs.getUpdatedAt(),
                rs.getReadStatus(),
                rs.getIsArchived() != null && rs.getIsArchived() == 1,
                rs.getArchivedAt(),
                rs.getLastViewedAt());
    }

    /** 返回与会话占用、过期判断一致的本地时间。 */
    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    /** 会话快照领域对象。 */
    public record ChatConversation(
            String id,
            String title,
            String modelName,
            String summary,
            int summaryThrough,
            String activeRequestId,
            LocalDateTime activeSince,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Integer readStatus,
            boolean archived,
            LocalDateTime archivedAt,
            LocalDateTime lastViewedAt) {}

    /** 对话消息领域对象。 */
    public record Message(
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
            LocalDateTime createdAt) {}
}
