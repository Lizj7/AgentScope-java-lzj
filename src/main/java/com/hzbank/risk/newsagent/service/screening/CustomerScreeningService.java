package com.hzbank.risk.newsagent.service.screening;

import com.hzbank.risk.newsagent.util.LogSupport;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.config.platform.ScreeningProperties;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasEdge;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.ResolvedArtifact;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.service.screening.CustomerLookupAdapter.LookupResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import com.hzbank.risk.newsagent.util.MdcThreadPoolExecutor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 阶段四确定性五步客户排查流水线服务。
 *
 * <p>基于阶段三传导分析产物（默认 {@code work/transmission_output.json}）依次完成：
 * 开关判定 → 渠道 A 具名企业查号 → 渠道 B 行业检索 → 渠道 C 上下游拓展 →
 * 渠道 D 关联图谱扩围 → 去重合并、宽表核验、精确汇总与原子落盘 {@code work/screening_result.json}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerScreeningService {

    /** 默认阶段三传导产物相对引用。 */
    public static final String DEFAULT_TRANSMISSION_REF = "work/transmission_output.json";

    /** 阶段四排查结果相对引用。 */
    public static final String SCREENING_RESULT_REF = "work/screening_result.json";

    /** 阶段四排查结果文件名。 */
    private static final String SCREENING_RESULT_FILE_NAME = "screening_result.json";

    /** 排查结果结构化 Schema 版本标识。 */
    public static final String SCHEMA_VERSION = "screening_result_v1";

    private static final String DEGREE_DIRECT = "直接";
    private static final String DEGREE_INDIRECT = "间接";
    private static final String DEGREE_CONDUCTION = "传导";
    private static final String STATUS_NO_ANALYZABLE = "无可分析对象";
    private static final String STATUS_NAMED = "具名";
    private static final int UPDOWN_BATCH_SIZE = 200;
    private static final long CANCEL_POLL_SLICE_MS = 100L;
    private static final long DEFAULT_CANCEL_CHECK_INTERVAL_MS = 600L;
    private static final int DISTRIBUTION_LIMIT = 10;
    private static final int MAX_SUMMARY_WARNINGS = 10;
    private static final int MAX_SAMPLE_DESC_CHARS = 80;

    private final ScreeningProperties screeningProperties;
    private final SandboxProperties sandboxProperties;
    private final CustomerLookupAdapter customerLookupAdapter;
    private final RiskProfileSnapshotService riskProfileSnapshotService;
    private final NewsCustUpdownRelationService newsCustUpdownRelationService;
    private final RelationAtlasAdapter relationAtlasAdapter;
    private final ObjectMapper objectMapper;

    /**
     * 【异步作业处理器调用 | asyncServiceJobExecutor】执行五步客户排查并落盘结果文件。
     *
     * @param ctx                     异步作业执行上下文（提供 taskWorkDir、进度汇报与取消信号）
     * @param transmissionArtifactRef 阶段三传导产物引用，为空时默认 {@code work/transmission_output.json}
     * @return 精简摘要、结果文件引用与 SHA-256 指纹
     */
    public AsyncJobOutcome execute(AsyncJobContext ctx, String transmissionArtifactRef) {
        long totalStart = System.nanoTime();
        CancellationMonitor cancelMonitor = new CancellationMonitor(ctx, DEFAULT_CANCEL_CHECK_INTERVAL_MS);
        cancelMonitor.check();
        String effectiveRef = StrUtil.isBlank(transmissionArtifactRef)
                ? DEFAULT_TRANSMISSION_REF
                : transmissionArtifactRef.trim();
        String workspaceRoot = sandboxProperties == null ? null : sandboxProperties.getWorkspaceRoot();
        ResolvedArtifact transmission = StageArtifactResolver.resolveAndRead(
                ctx.taskWorkDir(), workspaceRoot, effectiveRef, objectMapper);

        JsonNode root = transmission.json();
        String analysisStatus = text(root, "analysis_status");
        List<JsonNode> allowedCards = collectAllowedCards(root);

        List<String> warnings = Collections.synchronizedList(new ArrayList<>());
        ChannelStats stats = new ChannelStats();

        if (STATUS_NO_ANALYZABLE.equals(analysisStatus) || allowedCards.isEmpty()) {
            String skipReason = buildSkipReason(analysisStatus, root);
            log.info("[客户排查] 短路跳过正式排查 jobId={} status={} reason={} costMs={}",
                    ctx.jobId(), analysisStatus, LogSupport.summary(skipReason), LogSupport.costMs(totalStart));
            return writeAndBuildOutcome(
                    ctx, transmission.relativeRef(), false, skipReason, stats, warnings, List.of(), List.of(),
                    totalStart);
        }

        List<NamedEnterpriseTarget> namedTargets = extractNamedEnterprises(allowedCards);
        List<IndustryTarget> industryTargets = extractIndustryTargets(allowedCards);

        int concurrency = Math.max(1, screeningProperties.getPerTaskConcurrency());
        long timeoutMs = Math.max(10L, screeningProperties.getSingleCallTimeoutMs());
        int callPoolSize = Math.max(4, concurrency * 2);
        log.info("[客户排查] 开始阶段四客户排查 namedTargets={} industryKeywords={} concurrency={} timeoutMs={}",
                namedTargets.size(), industryTargets.size(), concurrency, timeoutMs);
        Semaphore semaphore = new Semaphore(concurrency);
        ExecutorService workerPool = screeningPool(concurrency, "screening-worker-");
        ExecutorService callPool = screeningPool(callPoolSize, "screening-call-");

        try {
            Map<String, Optional<LookupResult>> lookupCache = new ConcurrentHashMap<>();
            Map<String, String> knownCustNames = new ConcurrentHashMap<>();
            List<CandidateHit> allHits = new ArrayList<>();

            // Step 2A: 渠道 A 具名企业查号
            Map<String, SeedInfo> channelASeeds = executeChannelA(
                    ctx, cancelMonitor, namedTargets, semaphore, workerPool, callPool, timeoutMs,
                    lookupCache, knownCustNames, allHits, warnings, stats);

            // Step 2B: 渠道 B 行业检索（全量保留，不做甄别过滤）
            Map<String, SeedInfo> channelBSeeds = executeChannelB(
                    ctx, cancelMonitor, industryTargets, knownCustNames, allHits, warnings, stats);

            // Step 2C: 渠道 C 上下游拓展
            executeChannelC(
                    ctx, cancelMonitor, channelASeeds, channelBSeeds, semaphore, workerPool, callPool, timeoutMs,
                    lookupCache, knownCustNames, allHits, warnings, stats);

            // Step 2D: 渠道 D 关联图谱扩围
            executeChannelD(
                    ctx, cancelMonitor, channelASeeds, channelBSeeds, semaphore, workerPool, callPool, timeoutMs,
                    knownCustNames, allHits, warnings, stats);

            // Step 3: 去重合并 + 宽表核验 + 排序汇总 + 原子落盘
            cancelMonitor.check();
            long verifyStart = System.nanoTime();
            Map<String, MergedCandidate> mergedMap = mergeCandidates(allHits);
            stats.totalCandidatesBeforeSnapshot = mergedMap.size();

            List<ScreeningRecord> verifiedRecords = new ArrayList<>();
            List<String> notFoundCustNos = new ArrayList<>();
            if (!mergedMap.isEmpty()) {
                List<String> candidateIds = new ArrayList<>(mergedMap.keySet());
                Collections.sort(candidateIds);
                RiskProfileBatchCustInfoResult batchResult =
                        riskProfileSnapshotService.batchQueryCustInfoByCustNos(candidateIds);
                if (batchResult != null && batchResult.getRecords() != null) {
                    for (RiskProfileCustInfo info : batchResult.getRecords()) {
                        if (info == null || StrUtil.isBlank(info.getCustNo())) {
                            continue;
                        }
                        MergedCandidate merged = mergedMap.get(info.getCustNo().trim());
                        if (merged != null) {
                            verifiedRecords.add(new ScreeningRecord(info, merged));
                        }
                    }
                }
                if (batchResult != null && batchResult.getNotFoundCustNos() != null) {
                    notFoundCustNos.addAll(batchResult.getNotFoundCustNos());
                }
            }
            log.info("[客户排查] 宽表核验完成 candidates={} verified={} notFound={} costMs={}",
                    stats.totalCandidatesBeforeSnapshot, verifiedRecords.size(), notFoundCustNos.size(),
                    LogSupport.costMs(verifyStart));

            verifiedRecords.sort(RECORD_COMPARATOR);
            cancelMonitor.check();
            return writeAndBuildOutcome(
                    ctx, transmission.relativeRef(), true, null, stats, warnings, verifiedRecords, notFoundCustNos,
                    totalStart);
        } finally {
            workerPool.shutdownNow();
            callPool.shutdownNow();
        }
    }

    /** 收集全部允许正式排查的结果卡片。 */
    private List<JsonNode> collectAllowedCards(JsonNode root) {
        JsonNode results = root.path("results");
        if (!results.isArray()) {
            return List.of();
        }
        List<JsonNode> allowed = new ArrayList<>();
        for (JsonNode card : results) {
            if (card != null && card.path("formal_screening_allowed").asBoolean(false)) {
                allowed.add(card);
            }
        }
        return allowed;
    }

    /** 构造短路跳过正式排查时的业务可读原因。 */
    private String buildSkipReason(String analysisStatus, JsonNode root) {
        if (STATUS_NO_ANALYZABLE.equals(analysisStatus)) {
            return "阶段三传导分析状态为“无可分析对象”，已按规则跳过正式客户排查。";
        }
        List<String> notes = new ArrayList<>();
        JsonNode results = root.path("results");
        if (results.isArray()) {
            for (JsonNode card : results) {
                String basis = text(card, "analysis_basis");
                String note = text(card, "analysis_note");
                if (!basis.isEmpty() && !note.isEmpty()) {
                    notes.add(basis + "：" + note);
                } else if (!note.isEmpty()) {
                    notes.add(note);
                } else if (!basis.isEmpty()) {
                    notes.add("分析依据=" + basis);
                }
            }
        }
        if (notes.isEmpty()) {
            return "阶段三全部传导分析卡片的 formal_screening_allowed 均为 false，已按规则跳过正式客户排查。";
        }
        return "阶段三全部传导分析卡片不允许正式排查（" + String.join("；", notes) + "），已按规则跳过正式客户排查。";
    }

    /** 从允许正式排查的卡片中提取并去重具名企业清单。 */
    private List<NamedEnterpriseTarget> extractNamedEnterprises(List<JsonNode> allowedCards) {
        Map<String, NamedEnterpriseTarget> dedup = new LinkedHashMap<>();
        for (JsonNode card : allowedCards) {
            JsonNode enterprises = card.path("affected_enterprises");
            if (!enterprises.isArray()) {
                continue;
            }
            for (JsonNode item : enterprises) {
                if (item == null || !STATUS_NAMED.equals(text(item, "identification_status"))) {
                    continue;
                }
                String canonicalName = text(item, "canonical_name");
                String name = text(item, "name");
                if (canonicalName.isEmpty() && name.isEmpty()) {
                    continue;
                }
                String degree = normalizeDegree(text(item, "impact_degree"));
                String relationRole = text(item, "relation_role");
                String chainSummary = extractChainSummary(card, item);
                String key = (canonicalName.isEmpty() ? name : canonicalName) + "||" + name;
                NamedEnterpriseTarget candidate = new NamedEnterpriseTarget(
                        canonicalName, name, degree, relationRole, chainSummary);
                dedup.merge(key, candidate, (existing, incoming) ->
                        degreeRank(incoming.impactDegree()) < degreeRank(existing.impactDegree())
                                ? incoming : existing);
            }
        }
        return new ArrayList<>(dedup.values());
    }

    /** 从允许正式排查的卡片中提取并去重受影响行业及细分关键词清单。 */
    private List<IndustryTarget> extractIndustryTargets(List<JsonNode> allowedCards) {
        Map<String, IndustryTarget> dedup = new LinkedHashMap<>();
        for (JsonNode card : allowedCards) {
            JsonNode industries = card.path("affected_industries");
            if (!industries.isArray()) {
                continue;
            }
            for (JsonNode item : industries) {
                if (item == null) {
                    continue;
                }
                String degree = normalizeDegree(text(item, "impact_degree"));
                String chainSummary = extractChainSummary(card, item);
                addIndustryKeyword(dedup, text(item, "industry"), degree, chainSummary);
                addIndustryKeyword(dedup, text(item, "segment"), degree, chainSummary);
            }
        }
        return new ArrayList<>(dedup.values());
    }

    /** 将单个非空行业/细分关键词按最高传导级别去重加入目标表。 */
    private void addIndustryKeyword(
            Map<String, IndustryTarget> dedup, String keyword, String degree, String chainSummary) {
        if (keyword == null || keyword.isEmpty()) {
            return;
        }
        IndustryTarget target = new IndustryTarget(keyword, degree, chainSummary);
        dedup.merge(keyword, target, (existing, incoming) ->
                degreeRank(incoming.impactDegree()) < degreeRank(existing.impactDegree()) ? incoming : existing);
    }

    /** 按优先级提取传导链摘要：chain.steps → chain.mechanism_summary → factor_index → description → source_title。 */
    private String extractChainSummary(JsonNode card, JsonNode item) {
        JsonNode chain = item.path("chain");
        JsonNode steps = chain.path("steps");
        if (steps.isArray() && !steps.isEmpty()) {
            List<String> stepTexts = new ArrayList<>();
            for (JsonNode step : steps) {
                String val = step == null ? "" : step.asText("").trim();
                if (!val.isEmpty()) {
                    stepTexts.add(val);
                }
            }
            if (!stepTexts.isEmpty()) {
                return String.join(" → ", stepTexts);
            }
        }
        String summary = text(chain, "mechanism_summary");
        if (!summary.isEmpty()) {
            return summary;
        }
        String factorChain = resolveFactorChain(card, chain.path("factor_ids"));
        if (!factorChain.isEmpty()) {
            return factorChain;
        }
        String description = text(item, "description");
        if (!description.isEmpty()) {
            return description;
        }
        return text(card, "source_title");
    }

    /** 根据 factor_ids 从卡片的 factor_index 中串联可读因子名称链。 */
    private String resolveFactorChain(JsonNode card, JsonNode factorIds) {
        JsonNode factorIndex = card.path("factor_index");
        if (!factorIds.isArray() || factorIds.isEmpty() || !factorIndex.isArray()) {
            return "";
        }
        Map<String, String> nameById = new HashMap<>();
        for (JsonNode factor : factorIndex) {
            String fid = text(factor, "factor_id");
            String fname = text(factor, "name");
            if (!fid.isEmpty() && !fname.isEmpty()) {
                nameById.put(fid, fname);
            }
        }
        List<String> names = new ArrayList<>();
        for (JsonNode fidNode : factorIds) {
            String fname = nameById.get(fidNode.asText(""));
            if (fname != null && !fname.isEmpty()) {
                names.add(fname);
            }
        }
        return String.join(" → ", names);
    }

    /** Step 2A：并发执行具名企业查号（先 canonical_name，未命中再尝试 name）。 */
    private Map<String, SeedInfo> executeChannelA(
            AsyncJobContext ctx,
            CancellationMonitor cancelMonitor,
            List<NamedEnterpriseTarget> targets,
            Semaphore semaphore,
            ExecutorService workerPool,
            ExecutorService callPool,
            long timeoutMs,
            Map<String, Optional<LookupResult>> lookupCache,
            Map<String, String> knownCustNames,
            List<CandidateHit> allHits,
            List<String> warnings,
            ChannelStats stats) {
        cancelMonitor.check();
        Map<String, SeedInfo> channelASeeds = new LinkedHashMap<>();
        if (targets.isEmpty()) {
            return channelASeeds;
        }
        long channelStart = System.nanoTime();
        int warningsBefore = warnings.size();
        stats.channelAQueries = targets.size();
        safeReportProgress(ctx, "channel_a_lookup", 0, targets.size(), "具名企业查号 0/" + targets.size());

        List<Future<ChannelAOutcome>> futures = new ArrayList<>(targets.size());
        AtomicInteger doneCount = new AtomicInteger(0);
        Object progressLock = new Object();
        for (NamedEnterpriseTarget target : targets) {
            futures.add(workerPool.submit(() -> {
                cancelMonitor.check();
                Optional<LookupResult> matched = lookupNamedTarget(
                        cancelMonitor, target, semaphore, callPool, timeoutMs, lookupCache, warnings);
                safeReportConcurrentProgress(
                        ctx, progressLock, doneCount, "channel_a_lookup", targets.size(), "具名企业查号");
                return new ChannelAOutcome(target, matched);
            }));
        }

        List<ChannelAOutcome> outcomes = collectOrderedFutures(cancelMonitor, futures);
        for (ChannelAOutcome outcome : outcomes) {
            if (outcome == null || outcome.matched().isEmpty()) {
                continue;
            }
            LookupResult found = outcome.matched().get();
            NamedEnterpriseTarget target = outcome.target();
            String custNo = found.custNo();
            String displayName = firstNonBlank(found.custName(), target.canonicalName(), target.name(), custNo);
            knownCustNames.putIfAbsent(custNo, displayName);

            String relationDesc = buildChannelARelationDesc(target);
            String conductionPath = StrUtil.isNotBlank(target.chainSummary())
                    ? target.chainSummary()
                    : "舆情事件 → " + displayName;

            allHits.add(new CandidateHit(custNo, Channel.A, target.impactDegree(), relationDesc, conductionPath));
            mergeSeed(channelASeeds, custNo, target.impactDegree(), displayName, conductionPath);
        }
        stats.channelAHits = channelASeeds.size();
        log.info("[客户排查] 渠道A具名企业查号完成 queries={} hits={} warnings={} costMs={}",
                stats.channelAQueries, stats.channelAHits, Math.max(0, warnings.size() - warningsBefore),
                LogSupport.costMs(channelStart));
        return channelASeeds;
    }

    /** 构造渠道 A 业务可读的关系说明。 */
    private String buildChannelARelationDesc(NamedEnterpriseTarget target) {
        String base = DEGREE_DIRECT.equals(target.impactDegree())
                ? "舆情直接提及企业"
                : "舆情传导提及企业（" + target.impactDegree() + "）";
        if (StrUtil.isNotBlank(target.relationRole())) {
            return base + "（" + target.relationRole() + "）";
        }
        return base;
    }

    /** 对单个具名企业先查 canonical_name，未命中时再回退查 name。 */
    private Optional<LookupResult> lookupNamedTarget(
            CancellationMonitor cancelMonitor,
            NamedEnterpriseTarget target,
            Semaphore semaphore,
            ExecutorService callPool,
            long timeoutMs,
            Map<String, Optional<LookupResult>> lookupCache,
            List<String> warnings) {
        String primary = target.canonicalName();
        String fallback = target.name();
        if (StrUtil.isNotBlank(primary)) {
            Optional<LookupResult> first = lookupWithCacheAndGuard(
                    cancelMonitor, "渠道A具名企业查号", primary, semaphore, callPool, timeoutMs, lookupCache, warnings);
            if (first.isPresent()) {
                return first;
            }
        }
        if (StrUtil.isNotBlank(fallback) && !fallback.equals(primary)) {
            return lookupWithCacheAndGuard(
                    cancelMonitor, "渠道A具名企业查号", fallback, semaphore, callPool, timeoutMs, lookupCache, warnings);
        }
        return Optional.empty();
    }

    /** Step 2B：逐词执行受影响行业宽表检索，全量保留不做甄别过滤。 */
    private Map<String, SeedInfo> executeChannelB(
            AsyncJobContext ctx,
            CancellationMonitor cancelMonitor,
            List<IndustryTarget> targets,
            Map<String, String> knownCustNames,
            List<CandidateHit> allHits,
            List<String> warnings,
            ChannelStats stats) {
        cancelMonitor.check();
        Map<String, SeedInfo> channelBSeeds = new LinkedHashMap<>();
        if (targets.isEmpty()) {
            return channelBSeeds;
        }
        long channelStart = System.nanoTime();
        int warningsBefore = warnings.size();
        stats.channelBKeywords = targets.size();
        int done = 0;
        for (IndustryTarget target : targets) {
            cancelMonitor.check();
            String keyword = target.keyword();
            try {
                List<RiskProfileCustomerItem> items = riskProfileSnapshotService.searchByIndustryKeyword(keyword);
                if (items != null) {
                    for (RiskProfileCustomerItem item : items) {
                        if (item == null || StrUtil.isBlank(item.getCustNo())) {
                            continue;
                        }
                        String custNo = item.getCustNo().trim();
                        String custName = firstNonBlank(item.getCustName(), custNo);
                        knownCustNames.putIfAbsent(custNo, custName);
                        String relationDesc = "受影响行业（" + keyword + "）";
                        String conductionPath = StrUtil.isNotBlank(target.chainSummary())
                                ? target.chainSummary() + " → " + custName
                                : relationDesc + " → " + custName;
                        allHits.add(new CandidateHit(
                                custNo, Channel.B, target.impactDegree(), relationDesc, conductionPath));
                        mergeSeed(channelBSeeds, custNo, target.impactDegree(), custName, conductionPath);
                    }
                }
            } catch (CancellationException cancelled) {
                throw cancelled;
            } catch (Exception ex) {
                String msg = "渠道B行业检索失败[" + keyword + "]：" + safeErrorMessage(ex);
                log.warn("[客户排查] {}", msg);
                warnings.add(msg);
            }
            done++;
            safeReportProgress(ctx, "channel_b_industry", done, targets.size(),
                    "行业宽表检索 " + done + "/" + targets.size());
        }
        stats.channelBHits = channelBSeeds.size();
        log.info("[客户排查] 渠道B行业检索完成 keywords={} hits={} warnings={} costMs={}",
                stats.channelBKeywords, stats.channelBHits, Math.max(0, warnings.size() - warningsBefore),
                LogSupport.costMs(channelStart));
        return channelBSeeds;
    }

    /** Step 2C：按每批 200 户查询上下游关系，并对无客户号的关联企业按开关并发反查客户号。 */
    private void executeChannelC(
            AsyncJobContext ctx,
            CancellationMonitor cancelMonitor,
            Map<String, SeedInfo> channelASeeds,
            Map<String, SeedInfo> channelBSeeds,
            Semaphore semaphore,
            ExecutorService workerPool,
            ExecutorService callPool,
            long timeoutMs,
            Map<String, Optional<LookupResult>> lookupCache,
            Map<String, String> knownCustNames,
            List<CandidateHit> allHits,
            List<String> warnings,
            ChannelStats stats) {
        cancelMonitor.check();
        Map<String, SeedInfo> seeds = new LinkedHashMap<>(channelASeeds);
        if (screeningProperties.isExpandIndustryCustomersInUpdown()) {
            channelBSeeds.forEach((custNo, info) ->
                    mergeSeed(seeds, custNo, info.degree(), info.custName(), info.conductionPath()));
        }
        if (seeds.isEmpty()) {
            return;
        }
        long channelStart = System.nanoTime();
        int warningsBefore = warnings.size();
        List<String> seedIds = new ArrayList<>(seeds.keySet());
        stats.channelCSeeds = seedIds.size();

        Set<String> channelCHitCustNos = new LinkedHashSet<>();
        Map<String, List<PendingReverseLookup>> pendingByName = new LinkedHashMap<>();
        int totalBatches = (seedIds.size() + UPDOWN_BATCH_SIZE - 1) / UPDOWN_BATCH_SIZE;

        for (int batchIndex = 0; batchIndex < totalBatches; batchIndex++) {
            cancelMonitor.check();
            int from = batchIndex * UPDOWN_BATCH_SIZE;
            int to = Math.min(from + UPDOWN_BATCH_SIZE, seedIds.size());
            List<String> batch = seedIds.subList(from, to);
            List<NewsCustUpdownRelationItem> relations;
            try {
                relations = newsCustUpdownRelationService.queryByCustNos(batch);
            } catch (CancellationException cancelled) {
                throw cancelled;
            } catch (Exception ex) {
                String msg = "渠道C上下游批次查询失败[batch=" + (batchIndex + 1) + "]：" + safeErrorMessage(ex);
                log.warn("[客户排查] {}", msg);
                warnings.add(msg);
                continue;
            }
            if (relations != null) {
                for (NewsCustUpdownRelationItem rel : relations) {
                    if (rel == null) {
                        continue;
                    }
                    processUpdownRelation(
                            rel, seeds, knownCustNames, channelCHitCustNos, allHits, pendingByName);
                }
            }
            safeReportProgress(ctx, "channel_c_updown", batchIndex + 1, totalBatches,
                    "上下游拓展批次 " + (batchIndex + 1) + "/" + totalBatches);
        }

        if (screeningProperties.isEnableUpdownNameReverseLookup() && !pendingByName.isEmpty()) {
            cancelMonitor.check();
            List<String> uniqueNames = new ArrayList<>(pendingByName.keySet());
            stats.channelCReverseLookups = uniqueNames.size();
            List<Future<NameLookupOutcome>> futures = new ArrayList<>(uniqueNames.size());
            for (String companyName : uniqueNames) {
                futures.add(workerPool.submit(() -> {
                    cancelMonitor.check();
                    Optional<LookupResult> result = lookupWithCacheAndGuard(
                            cancelMonitor, "渠道C上下游反查", companyName,
                            semaphore, callPool, timeoutMs, lookupCache, warnings);
                    return new NameLookupOutcome(companyName, result);
                }));
            }
            List<NameLookupOutcome> lookupOutcomes = collectOrderedFutures(cancelMonitor, futures);
            for (NameLookupOutcome outcome : lookupOutcomes) {
                if (outcome == null || outcome.matched().isEmpty()) {
                    continue;
                }
                LookupResult found = outcome.matched().get();
                knownCustNames.putIfAbsent(found.custNo(), firstNonBlank(found.custName(), outcome.companyName()));
                List<PendingReverseLookup> entries = pendingByName.getOrDefault(outcome.companyName(), List.of());
                for (PendingReverseLookup entry : entries) {
                    channelCHitCustNos.add(found.custNo());
                    allHits.add(new CandidateHit(
                            found.custNo(), Channel.C, entry.targetDegree(),
                            entry.relationDesc(), entry.conductionPath()));
                }
            }
        }
        stats.channelCHits = channelCHitCustNos.size();
        log.info("[客户排查] 渠道C上下游拓展完成 seeds={} hits={} reverseLookups={} warnings={} costMs={}",
                stats.channelCSeeds, stats.channelCHits, stats.channelCReverseLookups,
                Math.max(0, warnings.size() - warningsBefore), LogSupport.costMs(channelStart));
    }

    /** 处理单条上下游关系记录：有客户号直接纳入，无客户号按企业名登记反查队列。 */
    private void processUpdownRelation(
            NewsCustUpdownRelationItem rel,
            Map<String, SeedInfo> seeds,
            Map<String, String> knownCustNames,
            Set<String> channelCHitCustNos,
            List<CandidateHit> allHits,
            Map<String, List<PendingReverseLookup>> pendingByName) {
        String sourceCustNo = StrUtil.trim(rel.getCustNo());
        SeedInfo seed = sourceCustNo == null ? null : seeds.get(sourceCustNo);
        if (seed == null) {
            return;
        }
        String sourceName = firstNonBlank(rel.getCustName(), seed.custName(), knownCustNames.get(sourceCustNo),
                sourceCustNo);
        String targetDegree = downgradeOneHop(seed.degree());
        String relationDesc = buildUpdownRelationDesc(sourceName, rel);
        String relatedName = StrUtil.trim(rel.getRelatedCompanyName());
        String relatedCustNo = StrUtil.trim(rel.getRelatedCompanyCustNo());
        String relatedDisplay = firstNonBlank(relatedName, relatedCustNo, "上下游关联方");
        String conductionPath = buildChainedPath(seed.conductionPath(), sourceName, relationDesc, relatedDisplay);

        if (StrUtil.isNotBlank(relatedCustNo)) {
            knownCustNames.putIfAbsent(relatedCustNo, relatedDisplay);
            channelCHitCustNos.add(relatedCustNo);
            allHits.add(new CandidateHit(relatedCustNo, Channel.C, targetDegree, relationDesc, conductionPath));
        } else if (screeningProperties.isEnableUpdownNameReverseLookup() && StrUtil.isNotBlank(relatedName)) {
            pendingByName.computeIfAbsent(relatedName, k -> new ArrayList<>())
                    .add(new PendingReverseLookup(targetDegree, relationDesc, conductionPath));
        }
    }

    /** 构造渠道 C 上下游业务可读关系说明（含占比说明）。 */
    private String buildUpdownRelationDesc(String sourceName, NewsCustUpdownRelationItem rel) {
        String typeName = firstNonBlank(rel.getRelationTypeName(), "上下游关联方");
        String base = sourceName + "的" + typeName;
        if (rel.getRatioValue() != null) {
            String ratioLabel = firstNonBlank(rel.getRatioTypeName(), "占比");
            String ratioText = rel.getRatioValue().stripTrailingZeros().toPlainString();
            return base + "（" + ratioLabel + ratioText + "%）";
        }
        return base;
    }

    /** Step 2D：有界并发调用关联图谱扩围，按跳数降级并逐户汇报进度。 */
    private void executeChannelD(
            AsyncJobContext ctx,
            CancellationMonitor cancelMonitor,
            Map<String, SeedInfo> channelASeeds,
            Map<String, SeedInfo> channelBSeeds,
            Semaphore semaphore,
            ExecutorService workerPool,
            ExecutorService callPool,
            long timeoutMs,
            Map<String, String> knownCustNames,
            List<CandidateHit> allHits,
            List<String> warnings,
            ChannelStats stats) {
        cancelMonitor.check();
        Map<String, SeedInfo> seeds = new LinkedHashMap<>(channelASeeds);
        if (screeningProperties.isExpandIndustryCustomersInAtlas()) {
            channelBSeeds.forEach((custNo, info) ->
                    mergeSeed(seeds, custNo, info.degree(), info.custName(), info.conductionPath()));
        }
        if (seeds.isEmpty()) {
            return;
        }
        long channelStart = System.nanoTime();
        int warningsBefore = warnings.size();

        List<Map.Entry<String, SeedInfo>> seedEntries = new ArrayList<>(seeds.entrySet());
        int total = seedEntries.size();
        stats.channelDSeeds = total;
        AtomicInteger completed = new AtomicInteger(0);
        Object progressLock = new Object();
        List<Future<AtlasQueryOutcome>> futures = new ArrayList<>(total);

        for (Map.Entry<String, SeedInfo> entry : seedEntries) {
            String seedCustNo = entry.getKey();
            SeedInfo seedInfo = entry.getValue();
            futures.add(workerPool.submit(() -> {
                cancelMonitor.check();
                RelaAtlasReturnObject atlas = null;
                try {
                    atlas = callWithGuard(cancelMonitor, semaphore, callPool, timeoutMs,
                            () -> relationAtlasAdapter.queryRelaData(seedCustNo));
                } catch (CancellationException cancelled) {
                    throw cancelled;
                } catch (TimeoutException timeout) {
                    String msg = "渠道D关联图谱查询超时[" + seedCustNo + "]（>" + timeoutMs + "ms）";
                    log.warn("[客户排查] 渠道D关联图谱查询超时 timeoutMs={}", timeoutMs);
                    warnings.add(msg);
                } catch (Exception ex) {
                    String msg = "渠道D关联图谱查询失败[" + seedCustNo + "]：" + safeErrorMessage(ex);
                    log.warn("[客户排查] 渠道D关联图谱查询失败 error={}", LogSupport.error(ex));
                    warnings.add(msg);
                }
                safeReportConcurrentProgress(
                        ctx, progressLock, completed, "channel_d_atlas", total, "关联图谱查询");
                cancelMonitor.check();
                return new AtlasQueryOutcome(seedCustNo, seedInfo, atlas);
            }));
        }

        List<AtlasQueryOutcome> outcomes = collectOrderedFutures(cancelMonitor, futures);
        Set<String> channelDHitCustNos = new LinkedHashSet<>();
        for (AtlasQueryOutcome outcome : outcomes) {
            if (outcome == null || outcome.atlas() == null || outcome.atlas().getNodes() == null) {
                continue;
            }
            collectAtlasHits(outcome, knownCustNames, channelDHitCustNos, allHits);
        }
        stats.channelDHits = channelDHitCustNos.size();
        log.info("[客户排查] 渠道D关联图谱扩围完成 seeds={} hits={} warnings={} costMs={}",
                stats.channelDSeeds, stats.channelDHits, Math.max(0, warnings.size() - warningsBefore),
                LogSupport.costMs(channelStart));
    }

    /** 按确定性规则解析单个中心客户的关联图谱节点，忽略 hop <= 0 的中心或未连通节点。 */
    private void collectAtlasHits(
            AtlasQueryOutcome outcome,
            Map<String, String> knownCustNames,
            Set<String> channelDHitCustNos,
            List<CandidateHit> allHits) {
        String seedCustNo = outcome.seedCustNo();
        SeedInfo seedInfo = outcome.seedInfo();
        RelaAtlasReturnObject atlas = outcome.atlas();
        List<RelaAtlasNode> nodes = atlas.getNodes();
        List<RelaAtlasEdge> edges = atlas.getEdges() == null ? List.of() : atlas.getEdges();

        String centerName = resolveAtlasCenterName(seedCustNo, seedInfo, nodes, knownCustNames);
        for (RelaAtlasNode node : nodes) {
            if (node == null || StrUtil.isBlank(node.getCustNo())) {
                continue;
            }
            String nodeCustNo = node.getCustNo().trim();
            Integer hop = node.getHopDistance();
            if (hop == null || hop <= 0 || seedCustNo.equals(nodeCustNo)) {
                continue;
            }
            String targetDegree = resolveAtlasDegree(seedInfo.degree(), hop);
            String pathDetail = resolveAtlasPathSummary(node, seedCustNo, nodeCustNo, hop, edges);
            String nodeDisplay = firstNonBlank(node.getCustName(), nodeCustNo);
            knownCustNames.putIfAbsent(nodeCustNo, nodeDisplay);

            String relationDesc = centerName + "关联图谱（" + hop + "跳：" + pathDetail + "）";
            String conductionPath = buildChainedPath(
                    seedInfo.conductionPath(), centerName, "关联图谱（" + pathDetail + "）", nodeDisplay);

            channelDHitCustNos.add(nodeCustNo);
            allHits.add(new CandidateHit(nodeCustNo, Channel.D, targetDegree, relationDesc, conductionPath));
        }
    }

    /** 解析关联图谱中心客户展示名称。 */
    private String resolveAtlasCenterName(
            String seedCustNo,
            SeedInfo seedInfo,
            List<RelaAtlasNode> nodes,
            Map<String, String> knownCustNames) {
        for (RelaAtlasNode node : nodes) {
            if (node != null && seedCustNo.equals(StrUtil.trim(node.getCustNo()))
                    && StrUtil.isNotBlank(node.getCustName())) {
                return node.getCustName().trim();
            }
        }
        return firstNonBlank(seedInfo.custName(), knownCustNames.get(seedCustNo), seedCustNo);
    }

    /** 根据中心客户传导级别与最短跳数计算图谱关联节点的传导级别。 */
    static String resolveAtlasDegree(String centerDegree, int hopDistance) {
        if (DEGREE_DIRECT.equals(centerDegree)) {
            return hopDistance == 1 ? DEGREE_INDIRECT : DEGREE_CONDUCTION;
        }
        return DEGREE_CONDUCTION;
    }

    /** 提取图谱节点的业务可读关系路径摘要（优先 shortestPathSummary，其次直连边标签）。 */
    private String resolveAtlasPathSummary(
            RelaAtlasNode node, String seedCustNo, String nodeCustNo, int hop, List<RelaAtlasEdge> edges) {
        String shortest = StrUtil.trim(node.getShortestPathSummary());
        if (StrUtil.isNotBlank(shortest)
                && !"中心主体".equals(shortest)
                && !"未连通中心主体".equals(shortest)) {
            return shortest;
        }
        for (RelaAtlasEdge edge : edges) {
            if (edge == null) {
                continue;
            }
            String from = StrUtil.trim(edge.getFromId());
            String to = StrUtil.trim(edge.getToId());
            boolean connected = (seedCustNo.equals(from) && nodeCustNo.equals(to))
                    || (seedCustNo.equals(to) && nodeCustNo.equals(from));
            if (connected) {
                String detail = firstNonBlank(edge.getEdgeLabelDetail(), edge.getEdgeLabel());
                if (!detail.isEmpty()) {
                    return detail;
                }
            }
        }
        return hop + "跳关联";
    }

    /** 合并多渠道候选命中：按 custNo 去重，传导级别取最高级，同级别按 A > C > D > B 选取主关系。 */
    private Map<String, MergedCandidate> mergeCandidates(List<CandidateHit> allHits) {
        Map<String, MergedCandidate> merged = new LinkedHashMap<>();
        for (CandidateHit hit : allHits) {
            merged.compute(hit.custNo(), (custNo, existing) -> {
                if (existing == null) {
                    EnumSet<Channel> channels = EnumSet.of(hit.channel());
                    return new MergedCandidate(
                            custNo, hit.conductionType(), hit.channel(),
                            hit.relationDesc(), hit.conductionPath(), channels);
                }
                existing.hitChannels().add(hit.channel());
                if (isHigherPriorityHit(hit, existing)) {
                    return new MergedCandidate(
                            custNo, hit.conductionType(), hit.channel(),
                            hit.relationDesc(), hit.conductionPath(), existing.hitChannels());
                }
                return existing;
            });
        }
        return merged;
    }

    /** 判定新命中是否优于已有主命中：先比传导级别（直接>间接>传导），同级别比渠道优先级（A>C>D>B）。 */
    private boolean isHigherPriorityHit(CandidateHit incoming, MergedCandidate existing) {
        int incomingDegree = degreeRank(incoming.conductionType());
        int existingDegree = degreeRank(existing.conductionType());
        if (incomingDegree != existingDegree) {
            return incomingDegree < existingDegree;
        }
        return incoming.channel().priorityRank() < existing.primaryChannel().priorityRank();
    }

    /** 构造全量 JSON 文件、原子落盘并生成精简摘要回执。 */
    private AsyncJobOutcome writeAndBuildOutcome(
            AsyncJobContext ctx,
            String sourceTransmissionFile,
            boolean formalScreeningExecuted,
            String skipReason,
            ChannelStats stats,
            List<String> warnings,
            List<ScreeningRecord> verifiedRecords,
            List<String> notFoundCustNos,
            long totalStartNanos) {
        int directCount = 0;
        int indirectCount = 0;
        int conductionCount = 0;
        BigDecimal totalUsedAmt = BigDecimal.ZERO;
        for (ScreeningRecord record : verifiedRecords) {
            String degree = record.merged().conductionType();
            if (DEGREE_DIRECT.equals(degree)) {
                directCount++;
            } else if (DEGREE_INDIRECT.equals(degree)) {
                indirectCount++;
            } else {
                conductionCount++;
            }
            if (record.info().getUsedAmt() != null) {
                totalUsedAmt = totalUsedAmt.add(record.info().getUsedAmt());
            }
        }
        totalUsedAmt = totalUsedAmt.setScale(2, RoundingMode.HALF_UP);

        ObjectNode summaryNode = objectMapper.createObjectNode();
        summaryNode.put("total_customers", verifiedRecords.size());
        summaryNode.put("direct_count", directCount);
        summaryNode.put("indirect_count", indirectCount);
        summaryNode.put("conduction_count", conductionCount);
        summaryNode.put("total_used_amt", totalUsedAmt);
        summaryNode.put("not_found_count", notFoundCustNos.size());

        ObjectNode channelStatsNode = buildChannelStatsNode(stats);
        ArrayNode warningsNode = objectMapper.createArrayNode();
        synchronized (warnings) {
            for (String w : warnings) {
                warningsNode.add(w);
            }
        }

        ArrayNode recordsNode = objectMapper.createArrayNode();
        for (ScreeningRecord record : verifiedRecords) {
            recordsNode.add(toFullRecordNode(record));
        }
        ArrayNode notFoundNode = objectMapper.createArrayNode();
        for (String missing : notFoundCustNos) {
            notFoundNode.add(missing);
        }

        ObjectNode fullDoc = objectMapper.createObjectNode();
        fullDoc.put("schema_version", SCHEMA_VERSION);
        fullDoc.put("source_transmission_file", sourceTransmissionFile);
        fullDoc.put("formal_screening_executed", formalScreeningExecuted);
        if (skipReason != null) {
            fullDoc.put("skip_reason", skipReason);
        } else {
            fullDoc.putNull("skip_reason");
        }
        fullDoc.set("summary", summaryNode);
        fullDoc.set("channel_stats", channelStatsNode);
        fullDoc.set("warnings", warningsNode);
        fullDoc.set("records", recordsNode);
        fullDoc.set("not_found_cust_nos", notFoundNode);

        String sha256 = writeAtomicallyAndHash(ctx.taskWorkDir(), fullDoc);
        log.info("[客户排查] 排查结果原子落盘完成 fileRef={} sha256={} executed={} totalCustomers={}"
                        + " direct={} indirect={} conduction={} totalUsedAmt={} warnings={} costMs={}",
                SCREENING_RESULT_REF, sha256, formalScreeningExecuted, verifiedRecords.size(),
                directCount, indirectCount, conductionCount, totalUsedAmt, warnings.size(),
                LogSupport.costMs(totalStartNanos));
        ObjectNode compactSummary = buildCompactSummary(
                sha256, formalScreeningExecuted, skipReason, summaryNode, channelStatsNode,
                warnings, verifiedRecords);
        return new AsyncJobOutcome(compactSummary, SCREENING_RESULT_REF, sha256);
    }

    /** 将渠道统计对象转换为 JSON 节点。 */
    private ObjectNode buildChannelStatsNode(ChannelStats stats) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("channel_a_queries", stats.channelAQueries);
        node.put("channel_a_hits", stats.channelAHits);
        node.put("channel_b_keywords", stats.channelBKeywords);
        node.put("channel_b_hits", stats.channelBHits);
        node.put("channel_c_seeds", stats.channelCSeeds);
        node.put("channel_c_hits", stats.channelCHits);
        node.put("channel_c_reverse_lookups", stats.channelCReverseLookups);
        node.put("channel_d_seeds", stats.channelDSeeds);
        node.put("channel_d_hits", stats.channelDHits);
        node.put("total_candidates_before_snapshot", stats.totalCandidatesBeforeSnapshot);
        return node;
    }

    /** 构造落盘文件中的单条完整排查客户记录（9 列实时宽表字段 + 传导与渠道溯源字段）。 */
    private ObjectNode toFullRecordNode(ScreeningRecord record) {
        RiskProfileCustInfo info = record.info();
        MergedCandidate merged = record.merged();
        ObjectNode node = objectMapper.createObjectNode();
        node.put("cust_no", info.getCustNo());
        putNullableText(node, "cust_name", info.getCustName());
        node.put("conduction_type", merged.conductionType());
        putNullableText(node, "industry_agg", info.getIndustryAgg());
        putNullableText(node, "node_name", info.getNodeName());
        putNullableText(node, "team_name", info.getTeamName());
        putNullableText(node, "busi_type", info.getBusiType());
        if (info.getUsedAmt() != null) {
            node.put("used_amt", info.getUsedAmt());
        } else {
            node.putNull("used_amt");
        }
        putNullableText(node, "biz_line", info.getBizLine());
        putNullableText(node, "guar_mode", info.getGuarMode());
        ArrayNode channels = node.putArray("hit_channels");
        for (Channel ch : Channel.values()) {
            if (merged.hitChannels().contains(ch)) {
                channels.add(ch.code());
            }
        }
        putNullableText(node, "relation_desc", merged.relationDesc());
        putNullableText(node, "conduction_path", merged.conductionPath());
        return node;
    }

    /** 构造回传给模型的精简摘要 JSON（仅保留统计、关键提醒与前 N 条代表样例）。 */
    private ObjectNode buildCompactSummary(
            String sha256,
            boolean formalScreeningExecuted,
            String skipReason,
            ObjectNode summaryNode,
            ObjectNode channelStatsNode,
            List<String> warnings,
            List<ScreeningRecord> verifiedRecords) {
        ObjectNode compact = objectMapper.createObjectNode();
        compact.put("screening_result_file_ref", SCREENING_RESULT_REF);
        compact.put("screening_result_sha256", sha256);
        compact.put("formal_screening_executed", formalScreeningExecuted);
        if (skipReason != null) {
            compact.put("skip_reason", skipReason);
        } else {
            compact.putNull("skip_reason");
        }
        compact.set("summary", summaryNode.deepCopy());
        compact.set("channel_stats", channelStatsNode.deepCopy());
        appendDistributions(compact, verifiedRecords);

        ArrayNode warningSlice = compact.putArray("warnings");
        synchronized (warnings) {
            int limit = Math.min(warnings.size(), MAX_SUMMARY_WARNINGS);
            for (int i = 0; i < limit; i++) {
                warningSlice.add(warnings.get(i));
            }
            if (warnings.size() > MAX_SUMMARY_WARNINGS) {
                warningSlice.add("其余 " + (warnings.size() - MAX_SUMMARY_WARNINGS)
                        + " 条告警请查看 " + SCREENING_RESULT_REF);
            }
        }

        int sampleLimit = Math.max(0, screeningProperties.getPreviewSampleLimit());
        ArrayNode sampleRecords = compact.putArray("sample_records");
        int count = Math.min(sampleLimit, verifiedRecords.size());
        for (int i = 0; i < count; i++) {
            sampleRecords.add(toSampleRecordNode(verifiedRecords.get(i)));
        }
        return compact;
    }

    /** 统计全量已核验客户，空级别也按固定顺序展示，不受样例条数限制。 */
    private void appendDistributions(ObjectNode compact, List<ScreeningRecord> records) {
        Map<String, GroupTotal> tiers = new LinkedHashMap<>();
        for (String tier : List.of(DEGREE_DIRECT, DEGREE_INDIRECT, DEGREE_CONDUCTION)) {
            tiers.put(tier, GroupTotal.EMPTY);
        }
        Map<String, GroupTotal> industries = new HashMap<>();
        Map<String, GroupTotal> branches = new HashMap<>();
        for (ScreeningRecord record : records) {
            RiskProfileCustInfo info = record.info();
            GroupTotal customer = new GroupTotal(1, info.getUsedAmt() == null ? BigDecimal.ZERO : info.getUsedAmt());
            tiers.merge(normalizeDegree(record.merged().conductionType()), customer, GroupTotal::plus);
            industries.merge(firstNonBlank(info.getIndustryAgg(), "未分类"), customer, GroupTotal::plus);
            branches.merge(firstNonBlank(info.getNodeName(), "未知机构"), customer, GroupTotal::plus);
        }
        appendGroups(compact.putArray("tier_summary"), "conduction_type", tiers);
        appendGroups(compact.putArray("industry_distribution"), "industry_agg", topGroups(industries));
        appendGroups(compact.putArray("branch_distribution"), "node_name", topGroups(branches));
    }

    /** 按余额、户数降序及名称升序稳定取前十，合并同名的“其他”项。 */
    private Map<String, GroupTotal> topGroups(Map<String, GroupTotal> groups) {
        var order = Comparator.comparing(GroupTotal::amount).thenComparingInt(GroupTotal::count).reversed();
        var sorted = groups.entrySet().stream()
                .sorted(Map.Entry.<String, GroupTotal>comparingByValue(order).thenComparing(Map.Entry::getKey))
                .toList();
        Map<String, GroupTotal> result = new LinkedHashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            var entry = sorted.get(i);
            result.merge(i < DISTRIBUTION_LIMIT ? entry.getKey() : "其他", entry.getValue(), GroupTotal::plus);
        }
        return result;
    }

    /** 对累计金额取分再差分，避免多组独立四舍五入导致合计与 summary 不一致。 */
    private void appendGroups(ArrayNode array, String field, Map<String, GroupTotal> groups) {
        BigDecimal cumulative = BigDecimal.ZERO;
        BigDecimal previous = BigDecimal.ZERO;
        for (var entry : groups.entrySet()) {
            GroupTotal total = entry.getValue();
            cumulative = cumulative.add(total.amount());
            BigDecimal rounded = cumulative.setScale(2, RoundingMode.HALF_UP);
            array.addObject().put(field, entry.getKey()).put("count", total.count())
                    .put("total_used_amt", rounded.subtract(previous));
            previous = rounded;
        }
    }

    /** 分组内的客户数和未舍入用信余额。 */
    private record GroupTotal(int count, BigDecimal amount) {
        private static final GroupTotal EMPTY = new GroupTotal(0, BigDecimal.ZERO);

        /** 无损合并客户或分组。 */
        GroupTotal plus(GroupTotal other) {
            return new GroupTotal(count + other.count, amount.add(other.amount));
        }
    }

    /** 构造精简代表客户样例条目，避免回传给模型的回执体积膨胀。 */
    private ObjectNode toSampleRecordNode(ScreeningRecord record) {
        RiskProfileCustInfo info = record.info();
        MergedCandidate merged = record.merged();
        ObjectNode node = objectMapper.createObjectNode();
        node.put("cust_no", info.getCustNo());
        putNullableText(node, "cust_name", info.getCustName());
        node.put("conduction_type", merged.conductionType());
        if (info.getUsedAmt() != null) {
            node.put("used_amt", info.getUsedAmt());
        } else {
            node.putNull("used_amt");
        }
        putNullableText(node, "node_name", info.getNodeName());
        putNullableText(node, "industry_agg", info.getIndustryAgg());
        putNullableText(node, "busi_type", info.getBusiType());
        putNullableText(node, "guar_mode", info.getGuarMode());
        ArrayNode channels = node.putArray("hit_channels");
        for (Channel ch : Channel.values()) {
            if (merged.hitChannels().contains(ch)) {
                channels.add(ch.code());
            }
        }
        putNullableText(node, "relation_desc", truncate(merged.relationDesc(), MAX_SAMPLE_DESC_CHARS));
        return node;
    }

    /** 原子落盘到 taskWorkDir/screening_result.json 并计算落盘字节的 SHA-256。 */
    private String writeAtomicallyAndHash(Path taskWorkDir, ObjectNode document) {
        if (taskWorkDir == null) {
            throw new IllegalStateException("任务工作目录不可用，无法写入排查结果文件。");
        }
        Path work = taskWorkDir.toAbsolutePath().normalize();
        Path target = work.resolve(SCREENING_RESULT_FILE_NAME).normalize();
        if (!target.startsWith(work)) {
            throw new IllegalStateException("排查结果文件路径越界：" + target);
        }
        Path tmp = work.resolve("." + SCREENING_RESULT_FILE_NAME + "." + UUID.randomUUID() + ".tmp").normalize();
        try {
            Files.createDirectories(work);
            byte[] bytes = objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(document)
                    .getBytes(StandardCharsets.UTF_8);
            String digest = sha256Hex(bytes);
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return digest;
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
                // 清理临时文件失败不覆盖主异常
            }
            throw new IllegalStateException("写入排查结果文件失败：" + ex.getMessage(), ex);
        }
    }

    /** 计算字节数组的小写十六进制 SHA-256 摘要。 */
    private static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** 带任务内缓存、有界并发信号量及超时保护的客户名查号。 */
    private Optional<LookupResult> lookupWithCacheAndGuard(
            CancellationMonitor cancelMonitor,
            String channelLabel,
            String rawKeyword,
            Semaphore semaphore,
            ExecutorService callPool,
            long timeoutMs,
            Map<String, Optional<LookupResult>> lookupCache,
            List<String> warnings) {
        String keyword = StrUtil.trim(rawKeyword);
        if (StrUtil.isBlank(keyword)) {
            return Optional.empty();
        }
        Optional<LookupResult> cached = lookupCache.get(keyword);
        if (cached != null) {
            return cached;
        }
        try {
            Optional<LookupResult> found = callWithGuard(
                    cancelMonitor, semaphore, callPool, timeoutMs, () -> customerLookupAdapter.lookupByName(keyword));
            Optional<LookupResult> normalized = found == null ? Optional.empty() : found;
            lookupCache.put(keyword, normalized);
            return normalized;
        } catch (CancellationException cancelled) {
            throw cancelled;
        } catch (TimeoutException timeout) {
            String msg = channelLabel + "超时[" + keyword + "]（>" + timeoutMs + "ms）";
            log.warn("[客户排查] {}超时 timeoutMs={}", channelLabel, timeoutMs);
            warnings.add(msg);
            return Optional.empty();
        } catch (Exception ex) {
            String msg = channelLabel + "失败[" + keyword + "]：" + safeErrorMessage(ex);
            log.warn("[客户排查] {}失败 error={}", channelLabel, LogSupport.error(ex));
            warnings.add(msg);
            return Optional.empty();
        }
    }

    /** 在信号量许可和单次超时保护下执行远端调用，并在等待切片间响应取消信号。 */
    private <T> T callWithGuard(
            CancellationMonitor cancelMonitor,
            Semaphore semaphore,
            ExecutorService callPool,
            long timeoutMs,
            Callable<T> task) throws Exception {
        cancelMonitor.check();
        boolean acquired = false;
        while (!acquired) {
            cancelMonitor.check();
            try {
                acquired = semaphore.tryAcquire(CANCEL_POLL_SLICE_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new CancellationException("Customer screening interrupted while acquiring permit");
            }
        }
        Future<T> future = null;
        try {
            cancelMonitor.check();
            future = callPool.submit(task);
            long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
            while (true) {
                cancelMonitor.check();
                long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
                if (remainingMs <= 0) {
                    future.cancel(true);
                    throw new TimeoutException("Remote call timed out after " + timeoutMs + "ms");
                }
                long waitMs = Math.min(CANCEL_POLL_SLICE_MS, remainingMs);
                try {
                    return future.get(waitMs, TimeUnit.MILLISECONDS);
                } catch (TimeoutException sliceTimeout) {
                    // 单切片超时，继续检查取消与总截止时间
                } catch (InterruptedException interrupted) {
                    future.cancel(true);
                    Thread.currentThread().interrupt();
                    throw new CancellationException("Customer screening interrupted during remote call");
                } catch (ExecutionException exec) {
                    Throwable cause = exec.getCause();
                    if (cause instanceof Exception causeEx) {
                        throw causeEx;
                    }
                    throw new RuntimeException(cause);
                }
            }
        } catch (CancellationException cancelled) {
            if (future != null) {
                future.cancel(true);
            }
            throw cancelled;
        } finally {
            semaphore.release();
        }
    }

    /** 按提交顺序收集并发任务结果；若触发取消则立即取消剩余未完成任务并抛出取消异常。 */
    private <T> List<T> collectOrderedFutures(CancellationMonitor cancelMonitor, List<Future<T>> futures) {
        List<T> results = new ArrayList<>(futures.size());
        try {
            for (Future<T> future : futures) {
                while (true) {
                    cancelMonitor.check();
                    try {
                        results.add(future.get(CANCEL_POLL_SLICE_MS, TimeUnit.MILLISECONDS));
                        break;
                    } catch (TimeoutException sliceTimeout) {
                        // 等待切片到期，继续检测取消状态
                    }
                }
            }
            return results;
        } catch (CancellationException cancelled) {
            cancelAll(futures);
            throw cancelled;
        } catch (InterruptedException interrupted) {
            cancelAll(futures);
            Thread.currentThread().interrupt();
            throw new CancellationException("Customer screening interrupted");
        } catch (ExecutionException exec) {
            cancelAll(futures);
            Throwable cause = exec.getCause();
            if (cause instanceof CancellationException cancelled) {
                throw cancelled;
            }
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Customer screening task execution failed", cause);
        }
    }

    /** 取消批次内所有未完成任务。 */
    private void cancelAll(List<? extends Future<?>> futures) {
        for (Future<?> future : futures) {
            future.cancel(true);
        }
    }

    /** 串行化并发场景的进度递增与上报，防止进度倒挂且容错非取消异常。 */
    private void safeReportConcurrentProgress(
            AsyncJobContext ctx,
            Object progressLock,
            AtomicInteger counter,
            String step,
            int total,
            String prefix) {
        synchronized (progressLock) {
            int done = counter.incrementAndGet();
            safeReportProgress(ctx, step, done, total, prefix + " " + done + "/" + total);
        }
    }

    /** 容错上报作业进度：忽略非取消运行时异常，避免进度落库抖动中断排查主流程。 */
    private void safeReportProgress(
            AsyncJobContext ctx, String step, int completed, int total, String message) {
        if (ctx == null) {
            return;
        }
        try {
            ctx.reportProgress(step, completed, total, message);
        } catch (CancellationException cancelled) {
            throw cancelled;
        } catch (RuntimeException ex) {
            log.warn("[screening] 进度汇报失败（已忽略，继续主流程） jobId={} step={} progress={}/{} err={}",
                    ctx.jobId(), step, completed, total, safeErrorMessage(ex));
        }
    }

    /** 合并同一客户号的种子信息，传导级别取最高级。 */
    private void mergeSeed(
            Map<String, SeedInfo> seeds, String custNo, String degree, String custName, String conductionPath) {
        seeds.merge(custNo, new SeedInfo(degree, custName, conductionPath), (existing, incoming) -> {
            if (degreeRank(incoming.degree()) < degreeRank(existing.degree())) {
                return incoming;
            }
            String mergedName = firstNonBlank(existing.custName(), incoming.custName());
            String mergedPath = firstNonBlank(existing.conductionPath(), incoming.conductionPath());
            return new SeedInfo(existing.degree(), mergedName, mergedPath);
        });
    }

    /** 构造带源头传导路径的延伸传导链描述。 */
    private String buildChainedPath(String sourcePath, String sourceName, String linkLabel, String targetName) {
        String prefix = StrUtil.isNotBlank(sourcePath) ? sourcePath : sourceName;
        return prefix + " → " + linkLabel + " → " + targetName;
    }

    /** 降一跳传导规则：直接→间接，间接→传导，传导→传导。 */
    static String downgradeOneHop(String degree) {
        if (DEGREE_DIRECT.equals(degree)) {
            return DEGREE_INDIRECT;
        }
        return DEGREE_CONDUCTION;
    }

    /** 规范化传导级别文本，未识别时保守归为传导。 */
    private static String normalizeDegree(String raw) {
        if (DEGREE_DIRECT.equals(raw) || DEGREE_INDIRECT.equals(raw) || DEGREE_CONDUCTION.equals(raw)) {
            return raw;
        }
        return DEGREE_CONDUCTION;
    }

    /** 返回传导级别排序权重（数值越小优先级越高：直接=1, 间接=2, 传导=3）。 */
    private static int degreeRank(String degree) {
        if (DEGREE_DIRECT.equals(degree)) {
            return 1;
        }
        if (DEGREE_INDIRECT.equals(degree)) {
            return 2;
        }
        return 3;
    }

    /** 写入可空字符串字段。 */
    private static void putNullableText(ObjectNode node, String field, String value) {
        if (value == null) {
            node.putNull(field);
        } else {
            node.put(field, value);
        }
    }

    /** 提取节点文本并去空白。 */
    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        JsonNode child = node.get(field);
        return child == null || child.isNull() ? "" : child.asText("").trim();
    }

    /** 返回首个非空白字符串，全部为空时返回空串。 */
    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (StrUtil.isNotBlank(candidate)) {
                return candidate.trim();
            }
        }
        return "";
    }

    /** 截断超长文本以控制精简摘要体积。 */
    private static String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, Math.max(0, maxChars - 1)) + "…";
    }

    /** 提取不含敏感堆栈的简洁错误摘要。 */
    private static String safeErrorMessage(Exception ex) {
        String simple = ex.getClass().getSimpleName();
        String msg = ex.getMessage();
        return StrUtil.isBlank(msg) ? simple : simple + "(" + truncate(msg.trim(), 60) + ")";
    }

    /** 保留固定池、无界队列和守护线程配置，按提交时快照透传排查作业上下文。 */
    private static ExecutorService screeningPool(int size, String prefix) {
        return new MdcThreadPoolExecutor(size, size, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(), daemonFactory(prefix));
    }

    /** 创建后台守护线程工厂，避免任务结束后阻塞 JVM 退出。 */
    private static ThreadFactory daemonFactory(String prefix) {
        AtomicInteger seq = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + seq.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
    }

    /** 最终排查名单确定性排序器：传导级别升序 → 用信余额降序(NULL 在后) → 客户号升序。 */
    private static final Comparator<ScreeningRecord> RECORD_COMPARATOR = Comparator
            .comparingInt((ScreeningRecord r) -> degreeRank(r.merged().conductionType()))
            .thenComparing(
                    (ScreeningRecord r) -> r.info().getUsedAmt(),
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(
                    (ScreeningRecord r) -> r.info().getCustNo(),
                    Comparator.nullsLast(String::compareTo));

    /** 排查渠道枚举，同时声明展示顺序（A/B/C/D）与同传导级别主关系优先级（A > C > D > B）。 */
    enum Channel {
        A("A", 1),
        B("B", 4),
        C("C", 2),
        D("D", 3);

        private final String code;
        private final int priorityRank;

        /** 初始化渠道编码与同级优先级。 */
        Channel(String code, int priorityRank) {
            this.code = code;
            this.priorityRank = priorityRank;
        }

        /** 返回渠道单字母编码。 */
        String code() {
            return code;
        }

        /** 返回同传导级别下的主关系优先级权重（越小越优先）。 */
        int priorityRank() {
            return priorityRank;
        }
    }

    /** 具名企业查号目标。 */
    private record NamedEnterpriseTarget(
            String canonicalName, String name, String impactDegree, String relationRole, String chainSummary) {}

    /** 行业检索目标。 */
    private record IndustryTarget(String keyword, String impactDegree, String chainSummary) {}

    /** 渠道 A 单个具名企业查号结果。 */
    private record ChannelAOutcome(NamedEnterpriseTarget target, Optional<LookupResult> matched) {}

    /** 渠道 C 企业名反查结果。 */
    private record NameLookupOutcome(String companyName, Optional<LookupResult> matched) {}

    /** 渠道 C 待反查关系条目。 */
    private record PendingReverseLookup(String targetDegree, String relationDesc, String conductionPath) {}

    /** 渠道 D 单个种子图谱查询结果。 */
    private record AtlasQueryOutcome(String seedCustNo, SeedInfo seedInfo, RelaAtlasReturnObject atlas) {}

    /** 上下游与图谱扩围种子客户元数据。 */
    private record SeedInfo(String degree, String custName, String conductionPath) {}

    /** 单条渠道候选命中记录。 */
    private record CandidateHit(
            String custNo, Channel channel, String conductionType, String relationDesc, String conductionPath) {}

    /** 按客户号去重合并后的候选记录。 */
    private record MergedCandidate(
            String custNo,
            String conductionType,
            Channel primaryChannel,
            String relationDesc,
            String conductionPath,
            EnumSet<Channel> hitChannels) {}

    /** 宽表核验通过后的最终排查客户条目。 */
    private record ScreeningRecord(RiskProfileCustInfo info, MergedCandidate merged) {}

    /** 任务内共享取消监测器：即时检查线程中断，并对跨副本 DB 取消轮询施加时间窗口节流。 */
    private static final class CancellationMonitor {
        private final AsyncJobContext ctx;
        private final long intervalNanos;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final AtomicLong lastCheckedNanos = new AtomicLong(0L);
        private final AtomicBoolean initialized = new AtomicBoolean(false);

        /** 初始化取消监测器与节流时间窗口。 */
        private CancellationMonitor(AsyncJobContext ctx, long intervalMs) {
            this.ctx = ctx;
            this.intervalNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(0L, intervalMs));
        }

        /** 检查线程中断或节流后的异步作业取消状态，取消时抛出 {@link CancellationException}。 */
        private void check() {
            if (Thread.currentThread().isInterrupted() || cancelled.get()) {
                throw new CancellationException("Customer screening cancelled");
            }
            if (ctx == null) {
                return;
            }
            long now = System.nanoTime();
            boolean shouldPoll = false;
            if (!initialized.get()) {
                if (initialized.compareAndSet(false, true)) {
                    lastCheckedNanos.set(now);
                    shouldPoll = true;
                }
            } else {
                long last = lastCheckedNanos.get();
                if (now - last >= intervalNanos && lastCheckedNanos.compareAndSet(last, now)) {
                    shouldPoll = true;
                }
            }
            if (shouldPoll && ctx.isCancelled()) {
                cancelled.set(true);
                throw new CancellationException("Customer screening cancelled");
            }
            if (cancelled.get()) {
                throw new CancellationException("Customer screening cancelled");
            }
        }
    }

    /** 各渠道排查过程统计计数。 */
    private static final class ChannelStats {
        private int channelAQueries;
        private int channelAHits;
        private int channelBKeywords;
        private int channelBHits;
        private int channelCSeeds;
        private int channelCHits;
        private int channelCReverseLookups;
        private int channelDSeeds;
        private int channelDHits;
        private int totalCandidatesBeforeSnapshot;
    }
}
