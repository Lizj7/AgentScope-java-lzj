package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.SessionTraceCache;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngRuntimeLockMapper;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.CreatedSession;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.LockedSession;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 子智能体三级并发限流与持久化排队调度器（Claw 模式核心调度组件）。
 *
 * <p>核心职责：
 * <ol>
 *   <li>接收主智能体 {@code dispatch_subagent} 派发请求，执行单轮幂等检查、白名单/依赖校验与引用产物安全拷贝至任务 {@code input/}；</li>
 *   <li>先落库为 {@code queued} 持久化状态并写入 {@code jng_chat_message_task} 多任务关联；</li>
 *   <li>执行三级并发限流（单对话 / 单操作员 / 平台全局）：有空余槽位立即原子提升为 {@code running} 并投递至执行器，超限时保持 {@code queued} 并返回精确排队位次；</li>
 *   <li>监听 {@link SubagentSlotReleasedEvent} 事件并辅以定时兜底扫描，在任务结束或进入 {@code waiting_human} 释放槽位时自动拉起下一条高优排队任务。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubagentTaskDispatcher {

    private static final int DEFAULT_PRIORITY = 0;
    private static final int HUMAN_RESUME_PRIORITY = 10;
    private static final String LOCK_KEY_SUBAGENT_DISPATCH = "subagent_dispatch";

    private final SupervisorProperties supervisorProperties;
    private final SupervisorTaskRepository supervisorTaskRepository;
    private final RuntimeConfigurationRepository configurationRepository;
    private final SessionCommandRepository sessionCommandRepository;
    private final SessionExecutionCoordinator executionCoordinator;
    private final RuntimeJournalService journalService;
    private final CutoverService cutoverService;
    private final ModelCatalogService modelCatalog;
    private final WorkflowManifestValidator workflowValidator;
    private final RuntimeStateCodec stateCodec;
    private final JngAgentRunMapper agentRunMapper;
    private final JngRuntimeLockMapper runtimeLockMapper;
    private final OpenSandboxLifecycleManager openSandboxLifecycleManager;
    private final TransactionTemplate transactions;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${nas.read}")
    private String archiveRoot;

    @Value("${nas.readWirte}")
    private String workspaceRoot;

    /** 当前副本实例标识（优先取 K8s Pod HOSTNAME），用于记录分布式锁持有者。 */
    private final String instanceId = resolveInstanceId();

    /**
     * 派发一个子智能体任务（幂等落库为 queued，并立即尝试按三级并发配额调度执行）。
     */
    public Optional<DispatchResult> dispatchSubagent(
            DispatchCommand cmd, WorkflowIntakeGateService.IntakeTurn intake) {
        long startNanos = System.nanoTime();
        // 1. 幂等校验：同一 (conversationId, dispatchRequestId, dispatchSeq) 不重复建任务
        Optional<JngAgentSessionEntity> existing =
                supervisorTaskRepository.findByDispatchKey(
                        cmd.conversationId(), cmd.dispatchRequestId(), cmd.dispatchSeq());
        if (existing.isPresent()) {
            JngAgentSessionEntity session = existing.get();
            int pos = RecordStatus.QUEUED.equals(session.getStatus())
                    ? supervisorTaskRepository.computeQueuePosition(session.getId())
                    : 0;
            log.info("[任务调度] 命中幂等派发，复用已有任务 sessionId={} status={} queuePos={} seq={}",
                    session.getId(), session.getStatus(), pos, cmd.dispatchSeq());
            return Optional.of(new DispatchResult(
                    session.getId(),
                    session.getAgentId(),
                    cmd.agentName(),
                    session.getTitle(),
                    session.getStatus(),
                    pos,
                    true));
        }

        // 仅新任务需要准入。工具已经核对派发白名单，判定只使用本轮原话，不信任任务摘要和引用产物。
        if (!intake.evaluateTarget(cmd.agentId()).accepted()) {
            return Optional.empty();
        }

        // 2. 校验目标子智能体定义、SKILL 编排与工作流定义
        cutoverService.requireSessionCreationAllowed();
        AgentDefinition agent =
                modelCatalog.forTask(
                        configurationRepository
                                .findCurrentAgent(cmd.agentId())
                                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND)),
                        cmd.modelName());
        String orchestrator =
                agent.skills().stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .map(SkillPackage::markdown)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new ApiRequestException(
                                                HttpStatus.UNPROCESSABLE_ENTITY,
                                                "目标子智能体缺少已发布的 orchestrator SKILL"));
        WorkflowManifestValidator.WorkflowSpec spec = null;
        if (workflowValidator.hasWorkflowManifest(orchestrator)) {
            try {
                spec = workflowValidator.parse(orchestrator);
            } catch (WorkflowDefinitionException exception) {
                throw new ApiRequestException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        Map.of("code", "invalid_workflow", "errors", exception.getErrors()));
            }
        }
        WorkflowState workflowState = (spec == null) ? null : WorkflowState.initial(spec.initial());

        // 3. 在事务内落库为 queued 并绑定 jng_chat_message_task
        final WorkflowManifestValidator.WorkflowSpec finalSpec = spec;
        String sessionId =
                transactions.execute(
                        status -> {
                            CreatedSession created =
                                    sessionCommandRepository.insertSession(
                                            agent.id(),
                                            agent.modelName(),
                                            cmd.taskBrief(),
                                            cmd.taskTitle(),
                                            finalSpec,
                                            workflowState,
                                            configurationRepository.bindingSnapshot(agent),
                                            stateCodec.emptyEnvelope(cutoverService.currentMode()),
                                            cmd.operNo(),
                                            cmd.nodeNo(),
                                            cmd.conversationId());
                            supervisorTaskRepository.updateDispatchMetadata(
                                    created.sessionId(),
                                    cmd.conversationId(),
                                    cmd.chatMessageId(),
                                    cmd.dispatchRequestId(),
                                    cmd.dispatchSeq(),
                                    cmd.priority() > 0 ? cmd.priority() : DEFAULT_PRIORITY,
                                    RecordStatus.QUEUED);
                            if (cmd.chatMessageId() != null && !cmd.chatMessageId().isBlank()) {
                                supervisorTaskRepository.bindMessageTask(
                                        cmd.conversationId(),
                                        cmd.chatMessageId(),
                                        created.sessionId(),
                                        agent.id(),
                                        cmd.dispatchSeq());
                            }
                            SessionTraceCache.remember(created.sessionId());
                            return created.sessionId();
                        });

        // 4. 若携带 referenceArtifactIds，校验归属后受控拷贝到新任务 input/ 目录
        stageReferenceArtifacts(
                sessionId, cmd.operNo(), cmd.conversationId(), cmd.referenceArtifactIds());

        // 5. 立即尝试抢占槽位调度执行；若满额则保持 queued
        tryDispatchPending();

        // 6. 读取最新状态与排队位次返回给主智能体
        JngAgentSessionEntity current =
                supervisorTaskRepository
                        .findOwnedSession(sessionId, cmd.conversationId(), cmd.operNo())
                        .orElseThrow();
        int queuePos =
                RecordStatus.QUEUED.equals(current.getStatus())
                        ? supervisorTaskRepository.computeQueuePosition(sessionId)
                        : 0;
        log.info(
                "[任务调度] 子任务派发完成 sessionId={} agent={} status={} queuePos={} refArtifactCount={} costMs={}",
                sessionId,
                agent.name(),
                current.getStatus(),
                queuePos,
                cmd.referenceArtifactIds() == null ? 0 : cmd.referenceArtifactIds().size(),
                LogSupport.costMs(startNanos));
        return Optional.of(new DispatchResult(
                sessionId,
                agent.id(),
                agent.name(),
                current.getTitle(),
                current.getStatus(),
                queuePos,
                false));
    }

    /**
     * 取消子任务：queued 直接置为 cancelled；running 触发 SDK 中断并标记终态，最后发布槽位释放事件。
     */
    public CancelResult cancelSubagentTask(
            String sessionId, String conversationId, String operNo, String reason) {
        JngAgentSessionEntity session =
                supervisorTaskRepository
                        .findOwnedSession(sessionId, conversationId, operNo)
                        .orElseThrow(() -> new ResourceNotFoundException("未找到属于当前对话的子任务: " + sessionId));
        String status = session.getStatus();
        if (RecordStatus.SUCCEEDED.equals(status)
                || RecordStatus.FAILED.equals(status)
                || RecordStatus.STOPPED.equals(status)
                || RecordStatus.CANCELLED.equals(status)) {
            return new CancelResult(sessionId, status, false, "任务已处于终态(" + status + ")，无需取消");
        }
        if (RecordStatus.QUEUED.equals(status)) {
            boolean cancelled = supervisorTaskRepository.cancelQueuedSession(sessionId);
            if (cancelled) {
                log.info("[任务调度] 已取消排队中子任务 sessionId={} reason={}", sessionId, LogSupport.summary(reason));
                return new CancelResult(sessionId, RecordStatus.CANCELLED, true, "已从排队队列取消");
            }
        }
        // running、waiting_async_job 或 waiting_human：先尝试本副本中断，再在事务内提交 DB 终态，提交后立即跨副本销毁沙箱容器
        boolean interrupted = executionCoordinator.stop(sessionId);
        String previousSandboxId = journalService.stopSession(sessionId);
        boolean sandboxKilled = openSandboxLifecycleManager.killSandboxQuietly(previousSandboxId);
        eventPublisher.publishEvent(new SubagentSlotReleasedEvent(sessionId, RecordStatus.STOPPED));
        log.info(
                "[任务调度] 已停止子任务并释放槽位 sessionId={} previousStatus={} interrupted={} sandboxId={}"
                        + " sandboxKilled={} reason={}",
                sessionId,
                status,
                interrupted,
                previousSandboxId,
                sandboxKilled,
                LogSupport.summary(reason));
        return new CancelResult(sessionId, RecordStatus.STOPPED, true, "已停止运行中的子任务并释放槽位");
    }

    /**
     * 【事件驱动 | Spring @EventListener(SubagentSlotReleasedEvent.class)】
     * 当任意子任务释放执行槽位（终态或 waiting_human）时立即尝试拉起下一条排队任务。
     */
    @EventListener(SubagentSlotReleasedEvent.class)
    public void onSlotReleased(SubagentSlotReleasedEvent event) {
        log.debug(
                "[任务调度] 收到槽位释放事件 sessionId={} status={}，尝试调度排队任务",
                event.sessionId(),
                event.terminalOrPausedStatus());
        tryDispatchPending();
    }

    /**
     * 【定时异步调度 | Spring @Scheduled(fixedDelayString)】
     * 低频兜底扫描 queued 队列，确保多实例部署或重启恢复场景下不漏拉排队任务。
     *
     * <p>空转（本轮无投递）仅打 DEBUG，避免每 5 秒 INFO 刷屏；有投递时打 INFO 记录数量与耗时。
     */
    @Scheduled(fixedDelayString = "${platform.supervisor.concurrency.poll-interval-ms:5000}")
    public void pollQueuedTasks() {
        try (MdcScope ignored = MdcScope.newTask()) {
            scanScheduledQueue();
        }
    }

    /** 定时轮询任务队列并统计投递数。 */
    private void scanScheduledQueue() {
        long startNanos = System.nanoTime();
        try {
            int dispatched = tryDispatchPending("scheduled");
            if (dispatched > 0) {
                log.info("[任务调度] 定时扫描完成 instance={} dispatched={} costMs={}",
                        instanceId, dispatched, LogSupport.costMs(startNanos));
            } else {
                log.debug("[任务调度] 定时扫描完成，本轮无投递 instance={} costMs={}",
                        instanceId, LogSupport.costMs(startNanos));
            }
        } catch (Exception e) {
            log.warn("[任务调度] 定时扫描 queued 队列异常 instance={} costMs={} error={}",
                    instanceId, LogSupport.costMs(startNanos), LogSupport.error(e));
        }
    }

    /**
     * 按三级并发配额（全局 → 单操作员 → 单对话）基于 TiDB 分布式行锁批量提升可执行的 {@code queued}
     * 任务至 {@code running}，随后在锁外投递执行器；若本副本线程池满载则退回 {@code queued} 交由其他副本执行。
     */
    public int tryDispatchPending() {
        try (MdcScope ignored = MdcScope.newTask()) {
            return tryDispatchPending("event");
        }
    }

    /** 带触发源标识的调度入口，便于日志区分"事件驱动补位"与"定时兜底扫描"两种来源。 */
    private int tryDispatchPending(String triggerSource) {
        List<PromotedCandidate> promoted = promoteEligibleCandidatesUnderDbLock();
        if (promoted.isEmpty()) {
            // 常态路径（无候选/配额满/未抢到行锁）用 debug，避免 INFO 刷屏；排查时调 DEBUG 可见
            log.debug("[任务调度] 本轮无可晋升任务 source={} instance={}", triggerSource, instanceId);
            return 0;
        }
        log.info("[任务调度] 晋升排队任务为运行态 source={} instance={} count={} globalMax={}",
                triggerSource, instanceId, promoted.size(), supervisorProperties.getConcurrency().getGlobalMax());
        int dispatched = 0;
        for (PromotedCandidate candidate : promoted) {
            try (MdcScope ignored = MdcScope.withTaskContext(
                    SessionTraceCache.resolve(candidate.sessionId()), null, candidate.operNo(),
                    candidate.conversationId(), candidate.sessionId(), null, null)) {
                try {
                    boolean accepted =
                            launchPromotedSession(candidate.sessionId(), candidate.conversationId());
                    if (accepted) {
                        dispatched++;
                    }
                } catch (RuntimeException e) {
                    log.error(
                            "[任务调度] 启动已提升子任务失败，回滚至 queued 等待其他副本接手 sessionId={}",
                            candidate.sessionId(),
                            e);
                    try {
                        supervisorTaskRepository.revertRunningToQueued(candidate.sessionId());
                    } catch (RuntimeException revertEx) {
                        log.warn(
                                "[任务调度] 回滚子任务至 queued 失败 sessionId={}",
                                candidate.sessionId(),
                                revertEx);
                    }
                }
            }
        }
        return dispatched;
    }

    /** 在 TiDB 短事务行锁内完成三级配额校验与 queued -> running 原子提升，事务提交后立即释放行锁。 */
    private List<PromotedCandidate> promoteEligibleCandidatesUnderDbLock() {
        List<PromotedCandidate> result =
                transactions.execute(
                        status -> {
                            acquireDispatchLock();
                            SupervisorProperties.Concurrency limits =
                                    supervisorProperties.getConcurrency();
                            long globalRunning = supervisorTaskRepository.countGlobalRunning();
                            if (globalRunning >= limits.getGlobalMax()) {
                                return List.of();
                            }
                            List<JngAgentSessionEntity> candidates =
                                    supervisorTaskRepository.listQueuedSessions(32);
                            if (candidates.isEmpty()) {
                                return List.of();
                            }
                            Map<String, Long> operatorRunningCache = new HashMap<>();
                            Map<String, Long> conversationRunningCache = new HashMap<>();
                            List<PromotedCandidate> promoted = new ArrayList<>();
                            for (JngAgentSessionEntity candidate : candidates) {
                                if (globalRunning >= limits.getGlobalMax()) {
                                    break;
                                }
                                String operNo = candidate.getOperNo();
                                if (operNo != null && !operNo.isBlank()) {
                                    long opRunning =
                                            operatorRunningCache.computeIfAbsent(
                                                    operNo,
                                                    supervisorTaskRepository::countOperatorRunning);
                                    if (opRunning >= limits.getPerOperator()) {
                                        continue;
                                    }
                                }
                                String convId = candidate.getConversationId();
                                if (convId != null && !convId.isBlank()) {
                                    long convRunning =
                                            conversationRunningCache.computeIfAbsent(
                                                    convId,
                                                    supervisorTaskRepository
                                                            ::countConversationRunning);
                                    if (convRunning >= limits.getPerConversation()) {
                                        continue;
                                    }
                                }
                                if (!supervisorTaskRepository.promoteQueuedToRunning(
                                        candidate.getId())) {
                                    continue;
                                }
                                promoted.add(new PromotedCandidate(candidate.getId(), convId, operNo));
                                globalRunning++;
                                if (operNo != null && !operNo.isBlank()) {
                                    operatorRunningCache.merge(operNo, 1L, Long::sum);
                                }
                                if (convId != null && !convId.isBlank()) {
                                    conversationRunningCache.merge(convId, 1L, Long::sum);
                                }
                            }
                            return promoted;
                        });
        return result == null ? List.of() : result;
    }

    /** 获取 TiDB 全局调度行锁（优先直接 FOR UPDATE，缺失哨兵行时自动幂等初始化）。 */
    private void acquireDispatchLock() {
        String locked = runtimeLockMapper.lockByKey(LOCK_KEY_SUBAGENT_DISPATCH);
        if (locked == null) {
            runtimeLockMapper.ensureLockRow(LOCK_KEY_SUBAGENT_DISPATCH, instanceId);
            runtimeLockMapper.lockByKey(LOCK_KEY_SUBAGENT_DISPATCH);
        }
        runtimeLockMapper.touchOwner(LOCK_KEY_SUBAGENT_DISPATCH, instanceId);
    }

    /** 将已从 queued 提升为 running 的会话构建检查点并投递给执行协调器（本地队列满载时退回 queued）。 */
    private boolean launchPromotedSession(String sessionId, String conversationId) {
        RuntimeCheckpoint checkpoint =
                transactions.execute(
                        status -> {
                            LockedSession locked =
                                    sessionCommandRepository.lockSession(sessionId).orElseThrow();
                            JngAgentRunEntity latestRun =
                                    agentRunMapper.selectOne(
                                            new LambdaQueryWrapper<JngAgentRunEntity>()
                                                    .eq(JngAgentRunEntity::getSessionId, sessionId)
                                                    .eq(JngAgentRunEntity::getStatus, RecordStatus.QUEUED)
                                                    .orderByDesc(JngAgentRunEntity::getCreatedAt)
                                                    .last("LIMIT 1"));
                            if (latestRun == null) {
                                throw new IllegalStateException("找不到子任务的运行记录: " + sessionId);
                            }
                            return sessionCommandRepository.checkpoint(
                                    locked,
                                    latestRun.getId(),
                                    latestRun.getInputText(),
                                    conversationId,
                                    AsyncServiceJobService.RESUME.equals(latestRun.getRunType())
                                            ? journalService.asyncResult(sessionId, latestRun.getId())
                                            : null);
                        });
        if (conversationId != null && !conversationId.isBlank()) {
            executionCoordinator.bindConversation(sessionId, conversationId);
        }
        boolean accepted = executionCoordinator.submitCheckpointAsync(checkpoint, true);
        log.info("[任务调度] 投递子任务检查点至执行池 sessionId={} runId={} isResume={} accepted={}",
                sessionId, checkpoint.runId(), checkpoint.externalResult() != null, accepted);
        return accepted;
    }

    /** 解析当前副本实例标识（优先 K8s Pod HOSTNAME，回退本机主机名与进程号）。 */
    private static String resolveInstanceId() {
        String host = System.getenv("HOSTNAME");
        if (host != null && !host.isBlank()) {
            return host.trim();
        }
        try {
            return InetAddress.getLocalHost().getHostName() + "-" + ProcessHandle.current().pid();
        } catch (Exception e) {
            return "node-" + ProcessHandle.current().pid();
        }
    }

    /** 锁内提升成功的候选任务摘要。 */
    private record PromotedCandidate(String sessionId, String conversationId, String operNo) {}

    /** 校验引用产物归属当前操作员与对话后，将其受控拷贝至新任务的 input/ 目录。 */
    private void stageReferenceArtifacts(
            String sessionId,
            String operNo,
            String conversationId,
            List<String> referenceArtifactIds) {
        if (referenceArtifactIds == null || referenceArtifactIds.isEmpty()) {
            return;
        }
        Path inputDir =
                Path.of(
                                workspaceRoot,
                                sanitizeSegment(operNo),
                                sanitizeSegment(conversationId),
                                "tasks",
                                sanitizeSegment(sessionId),
                                "input")
                        .toAbsolutePath()
                        .normalize();
        Path archiveBase = Path.of(archiveRoot).toAbsolutePath().normalize();
        try {
            Files.createDirectories(inputDir);
        } catch (IOException e) {
            log.warn("[任务调度] 创建任务 input 目录失败 sessionId={} dir={}", sessionId, inputDir, e);
            return;
        }
        for (String artifactId : referenceArtifactIds) {
            Optional<JngTaskArtifactEntity> owned =
                    supervisorTaskRepository.findOwnedArtifact(artifactId, conversationId, operNo);
            if (owned.isEmpty()) {
                log.warn("[任务调度] 忽略无权访问或不存在的引用产物 artifactId={}", artifactId);
                continue;
            }
            JngTaskArtifactEntity art = owned.get();
            Path source = archiveBase.resolve(art.getArchiveRelPath()).normalize();
            if (!source.startsWith(archiveBase) || !Files.isRegularFile(source)) {
                log.warn("[任务调度] 引用产物源文件不存在或路径越界 artifactId={} source={}", artifactId, source);
                continue;
            }
            Path dest = inputDir.resolve(art.getId() + "_" + art.getFileName()).normalize();
            if (!dest.startsWith(inputDir)) {
                continue;
            }
            try {
                Files.copy(source, dest, StandardCopyOption.REPLACE_EXISTING);
                log.info("[任务调度] 已注入引用产物到子任务 input/ artifactId={} dest={}", art.getId(), dest);
            } catch (IOException e) {
                log.warn("[任务调度] 拷贝引用产物失败 artifactId={}", artifactId, e);
            }
        }
    }

    /** 规范化任务目录的单个路径段。 */
    private String sanitizeSegment(String value) {
        if (value == null || value.isBlank()) {
            return "default";
        }
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** 派发命令入参。 */
    public record DispatchCommand(
            String conversationId,
            String chatMessageId,
            String dispatchRequestId,
            int dispatchSeq,
            String agentId,
            String agentName,
            String modelName,
            String taskTitle,
            String taskBrief,
            String operNo,
            String nodeNo,
            int priority,
            List<String> referenceArtifactIds) {
        /** 复制引用产物列表，避免派发过程中受到外部修改。 */
        public DispatchCommand {
            referenceArtifactIds =
                    referenceArtifactIds == null ? List.of() : new ArrayList<>(referenceArtifactIds);
        }
    }

    /** 派发结果回执。 */
    public record DispatchResult(
            String taskId,
            String agentId,
            String agentName,
            String title,
            String status,
            int queuePosition,
            boolean alreadyExisted) {}

    /** 取消子任务结果回执。 */
    public record CancelResult(String taskId, String status, boolean cancelled, String message) {}

    /** 人工检查点恢复后重新排队的优先级。 */
    public static int humanResumePriority() {
        return HUMAN_RESUME_PRIORITY;
    }
}
