package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageTaskEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageTaskMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngTaskArtifactMapper;
import com.hzbank.risk.newsagent.util.IdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 主子智能体多任务关联、三级并发统计与归档产物仓储（全部单表操作使用 MyBatis-Plus Wrapper）。
 */
@Repository
@RequiredArgsConstructor
public class SupervisorTaskRepository {

    private final JngAgentSessionMapper sessionMapper;
    private final JngChatMessageMapper chatMessageMapper;
    private final JngChatMessageTaskMapper messageTaskMapper;
    private final JngTaskArtifactMapper artifactMapper;

    // ==================== 多任务消息关联 (jng_chat_message_task) ====================

    /** 幂等绑定助手消息与子任务会话（单条消息可挂载多个并发子任务）。 */
    public void bindMessageTask(
            String conversationId,
            String chatMessageId,
            String taskSessionId,
            String agentId,
            int dispatchSeq) {
        Long exists =
                messageTaskMapper.selectCount(
                        new LambdaQueryWrapper<JngChatMessageTaskEntity>()
                                .eq(JngChatMessageTaskEntity::getChatMessageId, chatMessageId)
                                .eq(JngChatMessageTaskEntity::getTaskSessionId, taskSessionId));
        if (exists != null && exists > 0) {
            return;
        }
        JngChatMessageTaskEntity entity = new JngChatMessageTaskEntity();
        entity.setId(IdGenerator.bindingId());
        entity.setConversationId(conversationId);
        entity.setChatMessageId(chatMessageId);
        entity.setTaskSessionId(taskSessionId);
        entity.setAgentId(agentId);
        entity.setDispatchSeq(dispatchSeq);
        entity.setCreatedAt(LocalDateTime.now());
        messageTaskMapper.insert(entity);
    }

    /** 批量按消息 ID 查询关联的子任务列表，按 dispatch_seq 升序分组返回。 */
    public Map<String, List<JngChatMessageTaskEntity>> findTasksByMessageIds(Collection<String> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return Map.of();
        }
        List<JngChatMessageTaskEntity> rows =
                messageTaskMapper.selectList(
                        new LambdaQueryWrapper<JngChatMessageTaskEntity>()
                                .in(JngChatMessageTaskEntity::getChatMessageId, messageIds)
                                .orderByAsc(JngChatMessageTaskEntity::getDispatchSeq)
                                .orderByAsc(JngChatMessageTaskEntity::getCreatedAt));
        Map<String, List<JngChatMessageTaskEntity>> grouped = new LinkedHashMap<>();
        for (JngChatMessageTaskEntity row : rows) {
            grouped.computeIfAbsent(row.getChatMessageId(), k -> new java.util.ArrayList<>()).add(row);
        }
        return grouped;
    }

    // ==================== 派发幂等与会话查询 (jng_agent_session) ====================

    /** 按单轮派发幂等键 (conversationId, requestId, dispatchSeq) 查询已创建子任务。 */
    public Optional<JngAgentSessionEntity> findByDispatchKey(
            String conversationId, String dispatchRequestId, int dispatchSeq) {
        return Optional.ofNullable(
                sessionMapper.selectOne(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .eq(JngAgentSessionEntity::getConversationId, conversationId)
                                .eq(JngAgentSessionEntity::getDispatchRequestId, dispatchRequestId)
                                .eq(JngAgentSessionEntity::getDispatchSeq, dispatchSeq)
                                .last("LIMIT 1")));
    }

    /**
     * 查询指定对话下全部子任务会话（按创建时间升序），用于构建主智能体任务看板与进度查询。
     *
     * <p>除按 {@code jng_agent_session.conversation_id} 查询外，同时兜底合并历史通过
     * {@code jng_chat_message.task_session_id} 关联到本对话、但 session 行未回写 {@code conversation_id} 的手动拉起任务，
     * 防止主智能体漏看手动 {@code @} 发起的任务并误判重复派发。
     */
    public List<JngAgentSessionEntity> listSessionsByConversation(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return List.of();
        }
        List<JngAgentSessionEntity> directSessions =
                sessionMapper.selectList(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .eq(JngAgentSessionEntity::getConversationId, conversationId)
                                .orderByAsc(JngAgentSessionEntity::getCreatedAt));
        Set<String> existingIds = new LinkedHashSet<>();
        for (JngAgentSessionEntity s : directSessions) {
            if (s != null && s.getId() != null) {
                existingIds.add(s.getId());
            }
        }
        List<JngChatMessageEntity> legacyLinkedMsgs =
                chatMessageMapper.selectList(
                        new LambdaQueryWrapper<JngChatMessageEntity>()
                                .select(JngChatMessageEntity::getTaskSessionId)
                                .eq(JngChatMessageEntity::getConversationId, conversationId)
                                .isNotNull(JngChatMessageEntity::getTaskSessionId));
        Set<String> missingIds = new LinkedHashSet<>();
        for (JngChatMessageEntity msg : legacyLinkedMsgs) {
            String sid = msg.getTaskSessionId();
            if (sid != null && !sid.isBlank() && !existingIds.contains(sid)) {
                missingIds.add(sid);
            }
        }
        if (missingIds.isEmpty()) {
            return directSessions;
        }
        List<JngAgentSessionEntity> merged = new ArrayList<>(directSessions);
        List<JngAgentSessionEntity> legacySessions = sessionMapper.selectBatchIds(missingIds);
        if (legacySessions != null) {
            for (JngAgentSessionEntity s : legacySessions) {
                if (s != null && s.getId() != null && existingIds.add(s.getId())) {
                    merged.add(s);
                }
            }
        }
        merged.sort(
                Comparator.comparing(
                        JngAgentSessionEntity::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        return merged;
    }

    /** 按会话主键查询所属 conversationId（用于子任务完成事件反查所属对话并触发未读提醒）。 */
    public String findConversationIdBySessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        JngAgentSessionEntity entity =
                sessionMapper.selectOne(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .select(JngAgentSessionEntity::getConversationId)
                                .eq(JngAgentSessionEntity::getId, sessionId));
        return entity == null ? null : entity.getConversationId();
    }

    /**
     * 批量统计多个对话下的活跃子任务数（running / queued / waiting_human / waiting_async_job），一次 IN 查询避免 N+1。
     */
    public Map<String, ActiveTaskCounts> countActiveTasksByConversationIds(
            Collection<String> conversationIds) {
        if (conversationIds == null || conversationIds.isEmpty()) {
            return Map.of();
        }
        List<JngAgentSessionEntity> rows =
                sessionMapper.selectList(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .select(
                                        JngAgentSessionEntity::getConversationId,
                                        JngAgentSessionEntity::getStatus)
                                .in(JngAgentSessionEntity::getConversationId, conversationIds)
                                .in(
                                        JngAgentSessionEntity::getStatus,
                                        List.of(
                                                RecordStatus.RUNNING,
                                                RecordStatus.QUEUED,
                                                RecordStatus.WAITING_HUMAN,
                                                RecordStatus.WAITING_ASYNC_JOB)));
        Map<String, int[]> acc = new LinkedHashMap<>();
        for (JngAgentSessionEntity row : rows) {
            if (row.getConversationId() == null) {
                continue;
            }
            int[] counts = acc.computeIfAbsent(row.getConversationId(), k -> new int[4]);
            if (RecordStatus.RUNNING.equals(row.getStatus())) {
                counts[0]++;
            } else if (RecordStatus.QUEUED.equals(row.getStatus())) {
                counts[1]++;
            } else if (RecordStatus.WAITING_HUMAN.equals(row.getStatus())) {
                counts[2]++;
            } else if (RecordStatus.WAITING_ASYNC_JOB.equals(row.getStatus())) {
                counts[3]++;
            }
        }
        Map<String, ActiveTaskCounts> result = new LinkedHashMap<>();
        acc.forEach((cid, c) -> result.put(cid, new ActiveTaskCounts(c[0], c[1], c[2], c[3])));
        return result;
    }

    /** 单个对话下活跃子任务计数快照。 */
    public record ActiveTaskCounts(int running, int queued, int waitingHuman, int waitingAsyncJob) {
        public static final ActiveTaskCounts ZERO = new ActiveTaskCounts(0, 0, 0, 0);
    }

    /** 按会话主键查询子任务并校验归属当前对话与操作员（防止跨对话/跨操作员越权访问）。 */
    public Optional<JngAgentSessionEntity> findOwnedSession(
            String sessionId, String conversationId, String operNo) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        JngAgentSessionEntity entity = sessionMapper.selectById(sessionId);
        if (entity == null) {
            return Optional.empty();
        }
        if (conversationId != null
                && !conversationId.isBlank()
                && entity.getConversationId() != null
                && !conversationId.equals(entity.getConversationId())) {
            return Optional.empty();
        }
        if (operNo != null
                && !operNo.isBlank()
                && entity.getOperNo() != null
                && !entity.getOperNo().isBlank()
                && !operNo.equals(entity.getOperNo())) {
            return Optional.empty();
        }
        return Optional.of(entity);
    }

    // ==================== 三级并发计数与排队调度 ====================

    /** 统计全局当前处于 running 状态的活跃子任务数。 */
    public long countGlobalRunning() {
        Long count =
                sessionMapper.selectCount(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        return count == null ? 0L : count;
    }

    /** 统计指定操作员当前处于 running 状态的活跃子任务数。 */
    public long countOperatorRunning(String operNo) {
        if (operNo == null || operNo.isBlank()) {
            return 0L;
        }
        Long count =
                sessionMapper.selectCount(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .eq(JngAgentSessionEntity::getOperNo, operNo)
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        return count == null ? 0L : count;
    }

    /** 统计指定对话当前处于 running 状态的活跃子任务数。 */
    public long countConversationRunning(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return 0L;
        }
        Long count =
                sessionMapper.selectCount(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .eq(JngAgentSessionEntity::getConversationId, conversationId)
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        return count == null ? 0L : count;
    }

    /** 按优先级降序、入队时间升序加载待调度 queued 子任务候选列表。 */
    public List<JngAgentSessionEntity> listQueuedSessions(int limit) {
        return sessionMapper.selectList(
                new LambdaQueryWrapper<JngAgentSessionEntity>()
                        .eq(JngAgentSessionEntity::getStatus, RecordStatus.QUEUED)
                        .orderByDesc(JngAgentSessionEntity::getPriority)
                        .orderByAsc(JngAgentSessionEntity::getQueuedAt)
                        .orderByAsc(JngAgentSessionEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit)));
    }

    /** 计算指定 queued 任务在当前全局队列中的排队位次（从 1 开始；非 queued 返回 0）。 */
    public int computeQueuePosition(String sessionId) {
        List<JngAgentSessionEntity> queued = listQueuedSessions(200);
        for (int i = 0; i < queued.size(); i++) {
            if (sessionId.equals(queued.get(i).getId())) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * 原子条件更新：仅当会话仍处于 {@code queued} 时转为 {@code running}，防止多实例重复拉起。
     *
     * @return true 表示成功认领槽位并转入 running
     */
    public boolean promoteQueuedToRunning(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        int updated =
                sessionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentSessionEntity>()
                                .set(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING)
                                .set(JngAgentSessionEntity::getStartedAt, now)
                                .set(JngAgentSessionEntity::getUpdatedAt, now)
                                .eq(JngAgentSessionEntity::getId, sessionId)
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.QUEUED));
        return updated > 0;
    }

    /**
     * 原子回滚已提升但本副本线程池满载/启动失败的任务（running -> queued），
     * 释放槽位以便其他空闲副本接手执行。
     */
    public boolean revertRunningToQueued(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        int updated =
                sessionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentSessionEntity>()
                                .set(JngAgentSessionEntity::getStatus, RecordStatus.QUEUED)
                                .set(JngAgentSessionEntity::getStartedAt, null)
                                .set(JngAgentSessionEntity::getUpdatedAt, now)
                                .eq(JngAgentSessionEntity::getId, sessionId)
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        return updated > 0;
    }

    /** 原子取消排队中的任务（queued -> cancelled）。 */
    public boolean cancelQueuedSession(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        int updated =
                sessionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentSessionEntity>()
                                .set(JngAgentSessionEntity::getStatus, RecordStatus.CANCELLED)
                                .set(JngAgentSessionEntity::getFinishedAt, now)
                                .set(JngAgentSessionEntity::getUpdatedAt, now)
                                .eq(JngAgentSessionEntity::getId, sessionId)
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.QUEUED));
        return updated > 0;
    }

    /** 回写子任务关联的对话、消息与派发元数据。 */
    public void updateDispatchMetadata(
            String sessionId,
            String conversationId,
            String chatMessageId,
            String dispatchRequestId,
            Integer dispatchSeq,
            int priority,
            String initialStatus) {
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<JngAgentSessionEntity> wrapper =
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getConversationId, conversationId)
                        .set(JngAgentSessionEntity::getChatMessageId, chatMessageId)
                        .set(JngAgentSessionEntity::getDispatchRequestId, dispatchRequestId)
                        .set(JngAgentSessionEntity::getDispatchSeq, dispatchSeq)
                        .set(JngAgentSessionEntity::getPriority, priority)
                        .set(JngAgentSessionEntity::getStorageMode, "nas_task_workspace")
                        .set(JngAgentSessionEntity::getStatus, initialStatus)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, sessionId);
        if (RecordStatus.QUEUED.equals(initialStatus)) {
            wrapper.set(JngAgentSessionEntity::getQueuedAt, now);
            wrapper.set(JngAgentSessionEntity::getStartedAt, null);
        }
        sessionMapper.update(null, wrapper);
    }

    // ==================== 受控归档产物索引 (jng_task_artifact) ====================

    /** 登记一条受控归档产物记录。 */
    public JngTaskArtifactEntity insertArtifact(JngTaskArtifactEntity entity) {
        if (entity.getId() == null || entity.getId().isBlank()) {
            entity.setId(IdGenerator.artifactId());
        }
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(LocalDateTime.now());
        }
        artifactMapper.insert(entity);
        return entity;
    }

    /** 查询指定对话下的全部归档产物（按创建时间升序）。 */
    public List<JngTaskArtifactEntity> listArtifactsByConversation(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return List.of();
        }
        return artifactMapper.selectList(
                new LambdaQueryWrapper<JngTaskArtifactEntity>()
                        .eq(JngTaskArtifactEntity::getConversationId, conversationId)
                        .orderByAsc(JngTaskArtifactEntity::getCreatedAt));
    }

    /** 判断指定子任务是否已存在某类受控归档产物（用于跨副本幂等归档去重）。 */
    public boolean hasArchivedArtifact(String taskSessionId, String artifactType) {
        return hasArchivedArtifactForRun(taskSessionId, null, artifactType);
    }

    /** 按运行记录判断归档是否存在，未指定 runId 的历史调用仍按会话判断。 */
    public boolean hasArchivedArtifactForRun(String taskSessionId, String runId, String artifactType) {
        if (taskSessionId == null || taskSessionId.isBlank() || artifactType == null || artifactType.isBlank()) {
            return false;
        }
        Long count =
                artifactMapper.selectCount(
                        new LambdaQueryWrapper<JngTaskArtifactEntity>()
                                .eq(JngTaskArtifactEntity::getTaskSessionId, taskSessionId)
                                .eq(runId != null && !runId.isBlank(), JngTaskArtifactEntity::getRunId, runId)
                                .eq(JngTaskArtifactEntity::getArtifactType, artifactType));
        return count != null && count > 0;
    }

    /** 查询指定子任务下的全部归档产物。 */
    public List<JngTaskArtifactEntity> listArtifactsByTask(String taskSessionId) {
        if (taskSessionId == null || taskSessionId.isBlank()) {
            return List.of();
        }
        return artifactMapper.selectList(
                new LambdaQueryWrapper<JngTaskArtifactEntity>()
                        .eq(JngTaskArtifactEntity::getTaskSessionId, taskSessionId)
                        .orderByAsc(JngTaskArtifactEntity::getCreatedAt));
    }

    /** 按产物主键查询并校验归属当前操作员与对话。 */
    public Optional<JngTaskArtifactEntity> findOwnedArtifact(
            String artifactId, String conversationId, String operNo) {
        if (artifactId == null || artifactId.isBlank()) {
            return Optional.empty();
        }
        JngTaskArtifactEntity entity = artifactMapper.selectById(artifactId);
        if (entity == null) {
            return Optional.empty();
        }
        if (conversationId != null
                && !conversationId.isBlank()
                && !conversationId.equals(entity.getConversationId())) {
            return Optional.empty();
        }
        if (operNo != null
                && !operNo.isBlank()
                && entity.getOperNo() != null
                && !entity.getOperNo().isBlank()
                && !"default".equals(entity.getOperNo())
                && !operNo.equals(entity.getOperNo())) {
            return Optional.empty();
        }
        return Optional.of(entity);
    }
}
