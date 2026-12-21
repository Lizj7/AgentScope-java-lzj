package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.SessionTraceCache;
import com.hzbank.risk.newsagent.util.MdcUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngFileAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolCustomersMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.storage.NasTextWriter;
import com.hzbank.risk.newsagent.util.IdGenerator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行产物归档服务：仅在会话成功（succeeded）落库后，按四级 NAS 目录约定
 * 输出压缩短标题命名的分析过程 Markdown（`.md`）、终态 PDF 报告（含分析总结 + 排查客户名单）
 * 及终态排查名单 Excel（`.xlsx`），并受控归档至 {@code archives/artifacts/} 且登记到 {@code jng_file_asset}。
 *
 * <p>NAS 目录布局对齐主子 Agent 架构规范：
 * <pre>
 * {nas.read}/artifacts/{operNo}/{conversationId}/{sessionId}/{artifactId}/
 * {nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}/output/
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RunArchiveService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 单文本归档文件上限字节，超出截断尾部并加 [TRUNCATED] 标记。默认 50MB。 */
    private static final long MAX_FILE_BYTES = 52_428_800L;

    private static final String ANALYSIS_SUFFIX = "_分析过程.md";

    /** 排查名单 Excel 资源/产物类型标识（满足 jng_file_asset.resource_type varchar(20)）。 */
    private static final String RESOURCE_TYPE_REPORT_XLSX = "REPORT_XLSX";

    /** 排查名单 Excel MIME 类型。 */
    private static final String EXCEL_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final JngAgentSessionMapper sessionMapper;
    private final JngAgentStageResultMapper stageResultMapper;
    private final JngAgentRunEventMapper runEventMapper;
    private final JngFileAssetMapper fileAssetMapper;
    private final JngChatMessageMapper chatMessageMapper;
    private final BsgNewsPatrolReportMapper patrolReportMapper;
    private final BsgNewsPatrolCustomersMapper patrolCustomersMapper;
    private final NasTextWriter nasTextWriter;
    private final ObjectMapper objectMapper;
    private final TitleGenerateService titleGenerateService;
    private final PatrolReportPdfService patrolReportPdfService;
    private final PatrolListExcelService patrolListExcelService;
    private final SupervisorTaskRepository supervisorTaskRepository;
    private final TransactionTemplate transactions;
    private final PatrolPusherResolver pusherResolver;

    /** NAS 工作区根目录，复用 nas.readWirte（如 data/nas-data/workspaces）。 */
    @Value("${nas.readWirte}")
    private String workspaceRoot;

    /** NAS 受控归档根目录，复用 nas.read（如 data/nas-data/archives）。 */
    @Value("${nas.read}")
    private String archiveRoot;

    /** 仅保留正在归档的运行，已完成的运行由持久化产物索引去重。 */
    private final Set<String> archivingRuns = ConcurrentHashMap.newKeySet();

    /**
     * 【异步执行 | @Async 线程池: nasArchiveExecutor】
     * 成功会话 NAS 归档入口。
     */
    @Async("nasArchiveExecutor")
    public void archive(String sessionId, String operNo, String conversationId) {
        archiveSync(sessionId, null, operNo, conversationId);
    }

    /**
     * 【异步执行 | @Async 线程池: nasArchiveExecutor】
     * 指定运行记录 ID 的成功会话 NAS 归档入口。
     */
    @Async("nasArchiveExecutor")
    public void archive(String sessionId, String runId, String operNo, String conversationId) {
        archiveSync(sessionId, runId, operNo, conversationId);
    }

    /**
     * 【同步执行】
     * 成功会话 NAS 归档入口（兼容未传入 runId 的历史调用方）。
     */
    public void archiveSync(String sessionId, String operNo, String conversationId) {
        archiveSync(sessionId, null, operNo, conversationId);
    }

    /**
     * 【同步执行】
     * 成功会话 NAS 归档入口。由 SessionExecutionCoordinator
     * 在释放计算槽位前同步触发，保证任务到达终态时分析过程与 PDF/Excel 报告已完整落库；
     * 内部按 (sessionId, runId) 做进程级与跨副本幂等去重，异常仅记日志不回抛主流程。
     */
    public void archiveSync(String sessionId, String runId, String operNo, String conversationId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        var parent = MdcUtils.getCopyOfContextMap();
        boolean sameRun = sessionId.equals(parent.get(MdcUtils.SESSION_ID))
                && runId != null && runId.equals(parent.get(MdcUtils.RUN_ID));
        String job = sameRun ? parent.get(MdcUtils.JOB_ID) : null;
        try (MdcScope ignored = MdcScope.withTaskContext(SessionTraceCache.resolve(sessionId),
                null, operNo, conversationId, sessionId, runId, job)) {
            archiveRun(sessionId, runId, operNo, conversationId);
        }
    }

    /** 在已绑定本次会话的作用域内执行归档与去重。 */
    private void archiveRun(String sessionId, String runId, String operNo, String conversationId) {
        String normalizedRunId = runId == null || runId.isBlank() ? null : runId.trim();
        String dedupKey = normalizedRunId == null ? sessionId : sessionId + ":" + normalizedRunId;
        if (!archivingRuns.add(dedupKey)) {
            log.debug("[产物归档] 本副本正在归档该运行，跳过重复触发 sessionId={} runId={}",
                    sessionId, normalizedRunId);
            return;
        }
        long startNanos = System.nanoTime();
        String resolvedConversationId = conversationId;
        try {
            // 锁外先检查已完成的归档，避免重复生成标题和渲染文件。
            if (isAlreadyArchived(sessionId, normalizedRunId)) {
                log.debug("[产物归档] 运行已完成归档，跳过重复执行 sessionId={} runId={}",
                        sessionId, normalizedRunId);
                return;
            }
            resolvedConversationId = conversationId == null || conversationId.isBlank()
                    ? lookupConversationId(sessionId) : conversationId;
            MdcScope.putId(MdcUtils.CONV_ID, resolvedConversationId);
            // 1. 聚合查询会话、阶段产物与跨运行的推理事件（锁外只读，避免拉长数据库锁持有时间）
            List<AgentSessionSummaryProjection> sessions = sessionMapper.findSummaryById(sessionId, null);
            AgentSessionSummaryProjection sessionSummary = sessions.isEmpty() ? null : sessions.get(0);
            // 手动停止可能先于运行结果落库，过期的成功回调不能生成产物。
            if (sessionSummary == null || !RecordStatus.SUCCEEDED.equals(sessionSummary.getStatus())) {
                return;
            }
            List<JngAgentStageResultEntity> stages =
                    stageResultMapper.selectList(
                            new LambdaQueryWrapper<JngAgentStageResultEntity>()
                                    .eq(JngAgentStageResultEntity::getSessionId, sessionId)
                                    .orderByAsc(JngAgentStageResultEntity::getSequenceNo));
            List<JngAgentRunEventEntity> events =
                    runEventMapper.loadSessionTimelineEvents(
                            sessionId, List.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA"), 4000);

            // 2. 锁外完成 LLM 短标题生成与 Markdown 渲染
            String compactBaseName = resolveCompactBaseName(sessionId, sessionSummary);
            String artifactId = IdGenerator.artifactId();
            String processMarkdown =
                    renderProcessArchive(
                            sessionId, operNo, resolvedConversationId, sessionSummary, stages, events);
            String mdFileName = compactBaseName + ANALYSIS_SUFFIX;
            Path wsMdPath = resolveWorkspaceOutputPath(sessionId, operNo, resolvedConversationId, mdFileName);
            Path archiveMdPath =
                    resolveArchiveArtifactPath(sessionId, operNo, resolvedConversationId, artifactId, mdFileName);
            byte[] mdBytes = processMarkdown.getBytes(StandardCharsets.UTF_8);

            // 3. 在会话行锁保护下二次确认未归档，防止双副本重复写入 NAS 文件与产物索引
            boolean claimedAndPersisted =
                    persistAnalysisArchiveIdempotently(
                            sessionId,
                            normalizedRunId,
                            operNo,
                            resolvedConversationId,
                            artifactId,
                            sessionSummary,
                            stages,
                            processMarkdown,
                            mdFileName,
                            wsMdPath,
                            archiveMdPath,
                            mdBytes);
            if (!claimedAndPersisted) {
                log.info(
                        "[产物归档] 其他副本已并发完成归档，跳过重复写入 sessionId={} runId={} costMs={}",
                        sessionId,
                        normalizedRunId,
                        LogSupport.costMs(startNanos));
                return;
            }
            log.info("[产物归档] 分析过程 Markdown 归档完成 sessionId={} runId={} bytes={} archivePath={} costMs={}",
                    sessionId, normalizedRunId, mdBytes.length, LogSupport.summary(archiveMdPath),
                    LogSupport.costMs(startNanos));

            // 4. 生成并归档排查报告 PDF 与排查名单 Excel（含分析总结 + 排查客户名单）
            archivePatrolOutputsIfApplicable(
                    sessionId,
                    normalizedRunId,
                    operNo,
                    resolvedConversationId,
                    compactBaseName,
                    sessionSummary,
                    stages);
            log.info("[产物归档] 会话产物归档流程完成 sessionId={} runId={} totalCostMs={}",
                    sessionId, normalizedRunId, LogSupport.costMs(startNanos));
        } catch (Exception e) {
            log.error(
                    "[产物归档] 会话产物归档失败 sessionId={} runId={} operNo={} convId={} costMs={}",
                    sessionId,
                    normalizedRunId,
                    operNo,
                    resolvedConversationId,
                    LogSupport.costMs(startNanos),
                    e);
        } finally {
            archivingRuns.remove(dedupKey);
        }
    }

    /** 判断本次 run（未传 runId 时按 sessionId）是否已完成 ANALYSIS 受控归档。 */
    private boolean isAlreadyArchived(String sessionId, String runId) {
        if (supervisorTaskRepository == null) {
            return false;
        }
        return runId == null
                ? supervisorTaskRepository.hasArchivedArtifact(sessionId, "ANALYSIS")
                : supervisorTaskRepository.hasArchivedArtifactForRun(sessionId, runId, "ANALYSIS");
    }

    /**
     * 在 {@code jng_agent_session} 行锁内二次确认尚无本次 run 的 ANALYSIS 归档后，写入 NAS 文件并登记资产与产物索引。
     *
     * @return true 表示本副本成功落盘并登记；false 表示并发场景下已被其他副本先行归档
     */
    private boolean persistAnalysisArchiveIdempotently(
            String sessionId,
            String runId,
            String operNo,
            String conversationId,
            String artifactId,
            AgentSessionSummaryProjection sessionSummary,
            List<JngAgentStageResultEntity> stages,
            String processMarkdown,
            String mdFileName,
            Path wsMdPath,
            Path archiveMdPath,
            byte[] mdBytes) {
        if (transactions == null) {
            writeAndRegisterAnalysisArchive(
                    sessionId,
                    runId,
                    operNo,
                    conversationId,
                    artifactId,
                    sessionSummary,
                    stages,
                    processMarkdown,
                    mdFileName,
                    wsMdPath,
                    archiveMdPath,
                    mdBytes);
            return true;
        }
        Boolean persisted =
                transactions.execute(
                        status -> {
                            sessionMapper.lockSessionId(sessionId);
                            if (isAlreadyArchived(sessionId, runId)) {
                                return false;
                            }
                            writeAndRegisterAnalysisArchive(
                                    sessionId,
                                    runId,
                                    operNo,
                                    conversationId,
                                    artifactId,
                                    sessionSummary,
                                    stages,
                                    processMarkdown,
                                    mdFileName,
                                    wsMdPath,
                                    archiveMdPath,
                                    mdBytes);
                            return true;
                        });
        return Boolean.TRUE.equals(persisted);
    }

    /** 写入分析过程 Markdown 到 NAS 工作区/受控归档目录并登记 jng_file_asset 与 jng_task_artifact。 */
    private void writeAndRegisterAnalysisArchive(
            String sessionId,
            String runId,
            String operNo,
            String conversationId,
            String artifactId,
            AgentSessionSummaryProjection sessionSummary,
            List<JngAgentStageResultEntity> stages,
            String processMarkdown,
            String mdFileName,
            Path wsMdPath,
            Path archiveMdPath,
            byte[] mdBytes) {
        try {
            nasTextWriter.writeAtomic(wsMdPath, processMarkdown);
            nasTextWriter.writeAtomic(archiveMdPath, processMarkdown);
        } catch (Exception e) {
            throw new IllegalStateException("写入分析过程 Markdown 归档失败: " + sessionId, e);
        }
        persistFileAsset(
                sessionId,
                conversationId,
                "ANALYSIS",
                mdFileName,
                "text/markdown",
                mdBytes.length,
                archiveMdPath.toString());
        registerTaskArtifact(
                artifactId,
                operNo,
                conversationId,
                sessionId,
                runId,
                sessionSummary == null ? null : sessionSummary.getCurrentStage(),
                "ANALYSIS",
                mdFileName,
                "text/markdown",
                archiveMdPath,
                mdBytes,
                extractBriefSummary(stages, sessionSummary));
    }

    /**
     * 生成并归档终态排查报告 PDF 与排查名单 Excel：
     * <ul>
     *   <li>优先读取本会话落库的 {@code bsg_news_patrol_report} 与 {@code bsg_news_patrol_customers}；</li>
     *   <li>若无落库报表但存在阶段分析产物（如多阶段分析任务或落库失败兜底），则用终态阶段正文与摘要兜底生成 PDF，
     *       并输出包含表头的空排查名单 Excel；</li>
     *   <li>PDF 与 Excel 分别独立捕获异常，确保任一产物异常不影响另一产物归档。</li>
     * </ul>
     */
    private void archivePatrolOutputsIfApplicable(
            String sessionId,
            String runId,
            String operNo,
            String conversationId,
            String compactBaseName,
            AgentSessionSummaryProjection sessionSummary,
            List<JngAgentStageResultEntity> stages) {
        BsgNewsPatrolReportEntity report;
        List<BsgNewsPatrolCustomersEntity> customers = List.of();
        try {
            List<BsgNewsPatrolReportEntity> reports =
                    patrolReportMapper.selectList(
                            new LambdaQueryWrapper<BsgNewsPatrolReportEntity>()
                                    .eq(BsgNewsPatrolReportEntity::getSessionId, sessionId)
                                    .orderByDesc(BsgNewsPatrolReportEntity::getId)
                                    .last("LIMIT 1"));
            report = reports.isEmpty() ? null : reports.get(0);
            if (report == null && (stages == null || stages.isEmpty())) {
                // 普通单轮无阶段产物的通用问答不强行产出“排查报告 PDF”与“排查名单 Excel”
                return;
            }
            if (report != null && report.getUid() != null && !report.getUid().isBlank()) {
                customers =
                        patrolCustomersMapper.selectList(
                                new LambdaQueryWrapper<BsgNewsPatrolCustomersEntity>()
                                        .eq(BsgNewsPatrolCustomersEntity::getUid, report.getUid())
                                        .orderByAsc(BsgNewsPatrolCustomersEntity::getConductionType)
                                        .orderByDesc(BsgNewsPatrolCustomersEntity::getUsedAmt)
                                        .orderByAsc(BsgNewsPatrolCustomersEntity::getId));
            }
        } catch (Exception e) {
            log.error("[产物归档] 加载排查报告或客户名单失败 sessionId={}", sessionId, e);
            return;
        }

        archiveReportPdf(
                sessionId,
                runId,
                operNo,
                conversationId,
                compactBaseName,
                sessionSummary,
                stages,
                report,
                customers);
        archivePatrolListExcel(
                sessionId,
                runId,
                operNo,
                conversationId,
                compactBaseName,
                sessionSummary,
                customers);
    }

    /** 生成并归档终态排查报告 PDF。 */
    private void archiveReportPdf(
            String sessionId,
            String runId,
            String operNo,
            String conversationId,
            String compactBaseName,
            AgentSessionSummaryProjection sessionSummary,
            List<JngAgentStageResultEntity> stages,
            BsgNewsPatrolReportEntity report,
            List<BsgNewsPatrolCustomersEntity> customers) {
        long startNanos = System.nanoTime();
        try {
            String pusherName = pusherResolver.resolveByOperNo(operNo);
            byte[] pdfBytes;
            if (report != null) {
                pdfBytes = patrolReportPdfService.renderFromEntities(
                        report, customers, compactBaseName + "排查报告", pusherName);
            } else {
                JngAgentStageResultEntity lastStage = stages.get(stages.size() - 1);
                String reportTitle = compactBaseName + "分析报告";
                String summaryText = lastStage.getSummary();
                String markdown =
                        lastStage.getContentMarkdown() != null && !lastStage.getContentMarkdown().isBlank()
                                ? lastStage.getContentMarkdown()
                                : (sessionSummary == null ? "" : sessionSummary.getOutputText());
                pdfBytes =
                        patrolReportPdfService.renderReportPdf(
                                reportTitle,
                                null,
                                sessionId,
                                LocalDate.now().toString(),
                                summaryText,
                                markdown,
                                List.of(),
                                pusherName);
            }

            String pdfFileName = compactBaseName + "_排查报告.pdf";
            String pdfArtifactId = IdGenerator.artifactId();
            Path wsPdfPath = resolveWorkspaceOutputPath(sessionId, operNo, conversationId, pdfFileName);
            Path archivePdfPath =
                    resolveArchiveArtifactPath(sessionId, operNo, conversationId, pdfArtifactId, pdfFileName);
            nasTextWriter.writeAtomicBytes(wsPdfPath, pdfBytes);
            nasTextWriter.writeAtomicBytes(archivePdfPath, pdfBytes);
            persistFileAsset(
                    sessionId,
                    conversationId,
                    "REPORT_PDF",
                    pdfFileName,
                    "application/pdf",
                    pdfBytes.length,
                    archivePdfPath.toString());
            registerTaskArtifact(
                    pdfArtifactId,
                    operNo,
                    conversationId,
                    sessionId,
                    runId,
                    sessionSummary == null ? null : sessionSummary.getCurrentStage(),
                    "REPORT_PDF",
                    pdfFileName,
                    "application/pdf",
                    archivePdfPath,
                    pdfBytes,
                    report != null && report.getReportSummary() != null
                            ? report.getReportSummary()
                            : extractBriefSummary(stages, sessionSummary));
            log.info(
                    "[产物归档] 排查报告 PDF 归档完成 sessionId={} bytes={} customers={} archivePath={} costMs={}",
                    sessionId,
                    pdfBytes.length,
                    customers.size(),
                    LogSupport.summary(archivePdfPath),
                    LogSupport.costMs(startNanos));
        } catch (Exception e) {
            log.error("[产物归档] 排查报告 PDF 生成或归档失败 sessionId={} costMs={}",
                    sessionId, LogSupport.costMs(startNanos), e);
        }
    }

    /** 生成并归档终态排查名单 Excel（列顺序与排查报告 PDF 一致）。 */
    private void archivePatrolListExcel(
            String sessionId,
            String runId,
            String operNo,
            String conversationId,
            String compactBaseName,
            AgentSessionSummaryProjection sessionSummary,
            List<BsgNewsPatrolCustomersEntity> customers) {
        if (patrolListExcelService == null) {
            return;
        }
        long startNanos = System.nanoTime();
        try {
            byte[] xlsxBytes = patrolListExcelService.renderPatrolListExcel(customers);
            String xlsxFileName = compactBaseName + "_排查名单.xlsx";
            String xlsxArtifactId = IdGenerator.artifactId();
            Path wsXlsxPath = resolveWorkspaceOutputPath(sessionId, operNo, conversationId, xlsxFileName);
            Path archiveXlsxPath =
                    resolveArchiveArtifactPath(sessionId, operNo, conversationId, xlsxArtifactId, xlsxFileName);
            nasTextWriter.writeAtomicBytes(wsXlsxPath, xlsxBytes);
            nasTextWriter.writeAtomicBytes(archiveXlsxPath, xlsxBytes);
            persistFileAsset(
                    sessionId,
                    conversationId,
                    RESOURCE_TYPE_REPORT_XLSX,
                    xlsxFileName,
                    EXCEL_MEDIA_TYPE,
                    xlsxBytes.length,
                    archiveXlsxPath.toString());
            registerTaskArtifact(
                    xlsxArtifactId,
                    operNo,
                    conversationId,
                    sessionId,
                    runId,
                    sessionSummary == null ? null : sessionSummary.getCurrentStage(),
                    RESOURCE_TYPE_REPORT_XLSX,
                    xlsxFileName,
                    EXCEL_MEDIA_TYPE,
                    archiveXlsxPath,
                    xlsxBytes,
                    buildPatrolListSummary(customers));
            log.info(
                    "[产物归档] 排查名单 Excel 归档完成 sessionId={} bytes={} customers={} archivePath={} costMs={}",
                    sessionId,
                    xlsxBytes.length,
                    customers == null ? 0 : customers.size(),
                    LogSupport.summary(archiveXlsxPath),
                    LogSupport.costMs(startNanos));
        } catch (Exception e) {
            log.error("[产物归档] 排查名单 Excel 生成或归档失败 sessionId={} costMs={}",
                    sessionId, LogSupport.costMs(startNanos), e);
        }
    }

    /** 生成排查名单 Excel 归档产物摘要文本。 */
    private String buildPatrolListSummary(List<BsgNewsPatrolCustomersEntity> customers) {
        if (customers == null || customers.isEmpty()) {
            return "本次排查未命中行内有效用信客户（0 户）";
        }
        return "排查名单共 " + customers.size() + " 户客户";
    }

    /** 重试时复用首次归档的输出文件名，避免重新生成短标题后工作区同时展示两套名单。 */
    private String resolveCompactBaseName(String sessionId, AgentSessionSummaryProjection summary) {
        try {
            JngFileAssetEntity previous = fileAssetMapper.selectOne(
                    new LambdaQueryWrapper<JngFileAssetEntity>()
                            .eq(JngFileAssetEntity::getSessionId, sessionId)
                            .eq(JngFileAssetEntity::getResourceType, "ANALYSIS")
                            .orderByDesc(JngFileAssetEntity::getCreatedAt)
                            .last("LIMIT 1"));
            String name = previous == null ? null : previous.getRelativePath();
            if (name != null && name.endsWith(ANALYSIS_SUFFIX) && name.length() > ANALYSIS_SUFFIX.length()
                    && !name.contains("/") && !name.contains("\\")) {
                return name.substring(0, name.length() - ANALYSIS_SUFFIX.length());
            }
            String rawTitle = summary != null ? summary.getTitle() : null;
            if (rawTitle == null || rawTitle.isBlank()) {
                JngAgentSessionEntity session =
                        sessionMapper.selectOne(
                                new LambdaQueryWrapper<JngAgentSessionEntity>()
                                        .select(JngAgentSessionEntity::getTitle, JngAgentSessionEntity::getInputText)
                                        .eq(JngAgentSessionEntity::getId, sessionId));
                if (session != null) {
                    rawTitle = session.getTitle() != null && !session.getTitle().isBlank()
                            ? session.getTitle()
                            : session.getInputText();
                }
            }
            if (rawTitle != null && !rawTitle.isBlank()) {
                String compact = titleGenerateService.generateCompactFileName(rawTitle);
                if (compact != null && !compact.isBlank()) {
                    return compact;
                }
            }
        } catch (Exception e) {
            log.warn("[产物归档] 解析归档短标题失败，回退会话ID sessionId={} error={}",
                    sessionId, LogSupport.error(e));
        }
        return sanitizeSegment(sessionId);
    }

    /** conversationId 兜底反查：优先查 jng_agent_session.conversation_id，再兼容历史 jng_chat_message。 */
    private String lookupConversationId(String sessionId) {
        try {
            JngAgentSessionEntity session =
                    sessionMapper.selectOne(
                            new LambdaQueryWrapper<JngAgentSessionEntity>()
                                    .select(JngAgentSessionEntity::getConversationId)
                                    .eq(JngAgentSessionEntity::getId, sessionId));
            if (session != null && session.getConversationId() != null && !session.getConversationId().isBlank()) {
                return session.getConversationId();
            }
            JngChatMessageEntity boundMsg =
                    chatMessageMapper.selectOne(
                            new LambdaQueryWrapper<JngChatMessageEntity>()
                                    .select(JngChatMessageEntity::getConversationId)
                                    .eq(JngChatMessageEntity::getTaskSessionId, sessionId)
                                    .last("LIMIT 1"));
            String conv = boundMsg == null ? null : boundMsg.getConversationId();
            if (conv != null && !conv.isBlank()) {
                log.info("[产物归档] 兜底反查对话 ID 成功 sessionId={} convId={}", sessionId, conv);
                return conv;
            }
        } catch (Exception e) {
            log.warn("[产物归档] 兜底反查对话 ID 失败 sessionId={} error={}", sessionId, LogSupport.error(e));
        }
        return null;
    }

    /** 解析任务工作区输出路径：{nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}/output/{fileName} */
    private Path resolveWorkspaceOutputPath(
            String sessionId, String operNo, String conversationId, String fileName) {
        return Path.of(
                workspaceRoot,
                sanitizeSegment(operNo),
                sanitizeSegment(conversationId),
                "tasks",
                sanitizeSegment(sessionId),
                "output",
                fileName);
    }

    /** 解析受控归档路径：{nas.read}/artifacts/{operNo}/{conversationId}/{sessionId}/{artifactId}/{fileName} */
    private Path resolveArchiveArtifactPath(
            String sessionId, String operNo, String conversationId, String artifactId, String fileName) {
        return Path.of(
                archiveRoot,
                "artifacts",
                sanitizeSegment(operNo),
                sanitizeSegment(conversationId),
                sanitizeSegment(sessionId),
                sanitizeSegment(artifactId),
                fileName);
    }

    /** 路径段清洗：空值用 default，仅允许安全目录字符。 */
    private String sanitizeSegment(String value) {
        if (value == null || value.isBlank()) {
            return "default";
        }
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** 聚合渲染运行分析过程 Markdown 全文。 */
    String renderProcessArchive(
            String sessionId,
            String operNo,
            String conversationId,
            AgentSessionSummaryProjection session,
            List<JngAgentStageResultEntity> stages,
            List<JngAgentRunEventEntity> events) {
        StringBuilder sb = new StringBuilder(64 * 1024);
        String heading =
                session != null && session.getTitle() != null && !session.getTitle().isBlank()
                        ? session.getTitle().trim()
                        : sessionId;

        sb.append("# ").append(heading).append(" - 分析过程\n\n");
        sb.append("- **会话 ID**：`").append(sessionId).append("`\n");
        sb.append("- **操作员**：`").append(orDash(operNo)).append("`\n");
        sb.append("- **对话 ID**：`").append(orDash(conversationId)).append("`\n");
        if (session != null) {
            sb.append("- **智能体 ID**：`").append(orDash(session.getAgentId())).append("`\n");
            sb.append("- **执行状态**：`").append(orDash(session.getStatus())).append("`\n");
            sb.append("- **当前阶段**：`").append(orDash(session.getCurrentStage())).append("`\n");
            sb.append("- **使用模型**：`").append(orDash(session.getModelName())).append("`\n");
            sb.append("- **开始时间**：").append(fmtTs(session.getStartedAt())).append('\n');
            sb.append("- **结束时间**：").append(fmtTs(session.getFinishedAt())).append('\n');
        }
        sb.append("- **归档时间**：").append(fmtTs(LocalDateTime.now())).append("\n\n");

        sb.append("## 任务输入\n\n");
        sb.append(session != null && session.getInputText() != null ? session.getInputText() : "(no input)")
                .append("\n\n");

        List<JngAgentStageResultEntity> safeStages = stages == null ? List.of() : stages;
        sb.append("## 阶段执行结果（").append(safeStages.size()).append("）\n\n");
        for (int i = 0; i < safeStages.size(); i++) {
            JngAgentStageResultEntity s = safeStages.get(i);
            sb.append("### [").append(i + 1).append('/').append(safeStages.size()).append("] ")
                    .append(orDash(s.getStageName()))
                    .append(" (`").append(orDash(s.getStageCode())).append("`)\n\n");
            sb.append("- **状态**：`").append(orDash(s.getStatus()))
                    .append("` ｜ **序号**：").append(s.getSequenceNo()).append('\n');
            sb.append("- **摘要**：").append(orDash(s.getSummary())).append("\n\n");
            if (s.getContentMarkdown() != null && !s.getContentMarkdown().isBlank()) {
                sb.append(s.getContentMarkdown().trim()).append("\n\n");
            }
            if (s.getDataJson() != null && !s.getDataJson().isBlank()) {
                sb.append("```json\n").append(prettyJson(s.getDataJson())).append("```\n\n");
            }
        }

        sb.append("## 推理与过程记录\n\n");
        appendFilteredReasoningTrace(sb, events, session == null ? null : session.getOutputText());

        sb.append("## 最终输出\n\n");
        sb.append(session != null && session.getOutputText() != null ? session.getOutputText() : "(no output)")
                .append('\n');

        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FILE_BYTES) {
            log.warn("[产物归档] 分析过程正文超出上限，执行尾部截断 sessionId={} bytes={} maxBytes={}",
                    sessionId, bytes.length, MAX_FILE_BYTES);
            String cut = new String(bytes, 0, (int) MAX_FILE_BYTES, StandardCharsets.UTF_8);
            return cut + "\n\n> [TRUNCATED BY SIZE LIMIT]\n";
        }
        return sb.toString();
    }

    /**
     * 过滤运行事件流，仅提取可读的模型思考/说明文本（THINKING_BLOCK_DELTA / TEXT_BLOCK_DELTA），
     * 按块合并并去重终态正文，彻底剔除 TOOL_CALL_DELTA 等海量原始 JSON 碎片。
     */
    private void appendFilteredReasoningTrace(
            StringBuilder sb, List<JngAgentRunEventEntity> events, String finalOutputText) {
        if (events == null || events.isEmpty()) {
            sb.append("> 暂无模型推理文本记录\n\n");
            return;
        }
        String finalTrimmed = finalOutputText == null ? "" : finalOutputText.trim();
        java.util.Map<String, StringBuilder> mergedBlocks = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> blockKind = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> blockTime = new java.util.LinkedHashMap<>();

        for (JngAgentRunEventEntity e : events) {
            if (e == null) {
                continue;
            }
            String type = e.getEventType();
            if (!"THINKING_BLOCK_DELTA".equals(type) && !"TEXT_BLOCK_DELTA".equals(type)) {
                continue;
            }
            try {
                var node = objectMapper.readTree(e.getPayloadJson() == null ? "{}" : e.getPayloadJson());
                String text = node.has("text") ? node.get("text").asText("") : "";
                if (text.isEmpty()) {
                    continue;
                }
                String replyId = node.has("reply_id") ? node.get("reply_id").asText("") : "";
                String blockId = node.has("block_id") ? node.get("block_id").asText("") : "";
                String key = type + ":" + orDash(e.getRunId()) + ":" + replyId + ":" + blockId;
                mergedBlocks.computeIfAbsent(key, k -> new StringBuilder()).append(text);
                blockKind.putIfAbsent(key, "THINKING_BLOCK_DELTA".equals(type) ? "思考" : "过程说明");
                blockTime.putIfAbsent(key, fmtTs(e.getCreatedAt()));
            } catch (Exception ignored) {
                // 忽略异常单条载荷
            }
        }

        int index = 0;
        for (var entry : mergedBlocks.entrySet()) {
            String text = entry.getValue().toString().trim();
            if (text.length() < 4 || (!finalTrimmed.isEmpty() && finalTrimmed.equals(text))) {
                continue;
            }
            index++;
            String kind = blockKind.getOrDefault(entry.getKey(), "思考");
            String ts = blockTime.getOrDefault(entry.getKey(), "-");
            sb.append("### [").append(index).append("] ").append(kind).append("（").append(ts).append("）\n\n");
            sb.append(text).append("\n\n");
        }
        if (index == 0) {
            sb.append("> 本次运行未输出中间推理文本，完整结论见阶段产物与最终输出\n\n");
        }
    }

    /** 为空白字段提供 Markdown 占位符。 */
    private String orDash(String v) {
        return v == null || v.isBlank() ? "-" : v;
    }

    /** 格式化归档时间，缺失时显示短横线。 */
    private String fmtTs(LocalDateTime t) {
        return t == null ? "-" : TS.format(t);
    }

    /** 缩进阶段产物 JSON，解析失败时保留原文。 */
    private String prettyJson(String json) {
        if (json == null || json.isBlank()) {
            return "(empty)\n";
        }
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(objectMapper.readTree(json)) + "\n";
        } catch (Exception e) {
            return json + "\n";
        }
    }

    /** 将事件载荷压缩为单行 JSON。 */
    private String compactJson(String json) {
        if (json == null || json.isBlank()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(objectMapper.readTree(json));
        } catch (Exception e) {
            return json.replace("\n", "\\n");
        }
    }

    /** 将受控归档产物登记到 jng_task_artifact，供主智能体按归属权安全检索与读取。 */
    private void registerTaskArtifact(
            String artifactId,
            String operNo,
            String conversationId,
            String sessionId,
            String runId,
            String stageCode,
            String artifactType,
            String fileName,
            String mediaType,
            Path archiveFilePath,
            byte[] bytes,
            String summaryText) {
        try {
            Path root = Path.of(archiveRoot).toAbsolutePath().normalize();
            Path abs = archiveFilePath.toAbsolutePath().normalize();
            String relPath = abs.startsWith(root) ? root.relativize(abs).toString().replace('\\', '/') : fileName;
            JngTaskArtifactEntity art = new JngTaskArtifactEntity();
            art.setId(artifactId);
            art.setOperNo(operNo == null || operNo.isBlank() ? "default" : operNo);
            art.setConversationId(conversationId == null || conversationId.isBlank() ? "default" : conversationId);
            art.setTaskSessionId(sessionId);
            if (runId != null && !runId.isBlank()) {
                art.setRunId(runId);
            }
            art.setStageCode(stageCode);
            art.setArtifactType(artifactType);
            art.setFileName(fileName);
            art.setMediaType(mediaType);
            art.setArchiveRelPath(relPath);
            art.setSha256(sha256Hex(bytes));
            art.setSizeBytes((long) bytes.length);
            art.setSummaryText(summaryText);
            supervisorTaskRepository.insertArtifact(art);
        } catch (Exception e) {
            log.warn("[产物归档] 登记任务产物索引失败 sessionId={} artifactType={} error={}",
                    sessionId, artifactType, LogSupport.error(e));
        }
    }

    /** 优先提取末阶段摘要，缺失时截取会话输出。 */
    private String extractBriefSummary(
            List<JngAgentStageResultEntity> stages, AgentSessionSummaryProjection sessionSummary) {
        if (stages != null && !stages.isEmpty()) {
            String s = stages.get(stages.size() - 1).getSummary();
            if (s != null && !s.isBlank()) {
                return s.length() > 1500 ? s.substring(0, 1500) : s;
            }
        }
        if (sessionSummary != null && sessionSummary.getOutputText() != null) {
            String out = sessionSummary.getOutputText().trim();
            return out.length() > 800 ? out.substring(0, 800) : out;
        }
        return "";
    }

    /** 计算归档内容的 SHA-256 校验值。 */
    private String sha256Hex(byte[] bytes) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) {
            return "";
        }
    }

    /** 将归档文件元数据登记到 jng_file_asset，供前端检索、在线预览与下载。 */
    private void persistFileAsset(
            String sessionId,
            String conversationId,
            String resourceType,
            String relativePath,
            String mediaType,
            int sizeBytes,
            String fileUrl) {
        try {
            // 同一会话的 relative_path 唯一。只刷新下载索引，历史文件仍由各自的 artifactId 定位。
            String owner = conversationId == null || conversationId.isBlank() ? "default" : conversationId;
            int refreshed = fileAssetMapper.update(
                    new LambdaUpdateWrapper<JngFileAssetEntity>()
                            .eq(JngFileAssetEntity::getSessionId, sessionId)
                            .eq(JngFileAssetEntity::getRelativePath, relativePath)
                            .eq(JngFileAssetEntity::getResourceType, resourceType)
                            .set(JngFileAssetEntity::getConversationId, owner)
                            .set(JngFileAssetEntity::getMediaType, mediaType)
                            .set(JngFileAssetEntity::getSizeBytes, sizeBytes)
                            .set(JngFileAssetEntity::getFileUrl, fileUrl));
            if (refreshed > 0) {
                return;
            }
            JngFileAssetEntity asset = new JngFileAssetEntity();
            asset.setId(IdGenerator.fileAssetId());
            asset.setConversationId(owner);
            asset.setSessionId(sessionId);
            asset.setResourceType(resourceType);
            asset.setRelativePath(relativePath);
            asset.setContent("");
            asset.setMediaType(mediaType);
            asset.setSizeBytes(sizeBytes);
            asset.setChecksum("");
            asset.setFileUrl(fileUrl);
            fileAssetMapper.insert(asset);
            log.info("[产物归档] 已登记归档文件资产 sessionId={} resourceType={} sizeBytes={} filePath={}",
                    sessionId, resourceType, sizeBytes, LogSupport.summary(fileUrl));
        } catch (Exception e) {
            log.warn("[产物归档] 登记归档文件资产失败 sessionId={} resourceType={} error={}",
                    sessionId, resourceType, LogSupport.error(e));
        }
    }
}
