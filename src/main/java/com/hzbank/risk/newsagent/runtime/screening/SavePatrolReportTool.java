package com.hzbank.risk.newsagent.runtime.screening;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeExecutionContext;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.ResolvedArtifact;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.StageArtifactException;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 阶段四同步受控落库工具（{@code SavePatrolReport}）。
 *
 * <p>从当前任务工作区安全读取 {@code screening_result_file_ref}，与当前会话最新已完成
 * {@code ExecuteCustomerScreening} 异步作业记录的 {@code result_sha256} 严格核对，
 * 防止篡改或未排查直接落库；校验通过后若同会话已落库则返回幂等成功回执避免恢复轮重试死锁，
 * 否则自动组装全部排查客户（含关联关系与传导路径）并落库。
 */
@Slf4j
public final class SavePatrolReportTool extends ToolBase {

    /** 固定受控工具名称。 */
    public static final String TOOL_NAME = "SavePatrolReport";

    private static final int MAX_SUMMARY_LENGTH = 300;
    private static final DateTimeFormatter WARNING_DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final NewsPatrolService newsPatrolService;
    private final AsyncServiceJobRepository asyncServiceJobRepository;
    private final BsgNewsPatrolReportMapper patrolReportMapper;

    /** 构造受控落库工具实例并声明模型可见参数 Schema。 */
    public SavePatrolReportTool(
            NewsPatrolService newsPatrolService,
            AsyncServiceJobRepository asyncServiceJobRepository,
            BsgNewsPatrolReportMapper patrolReportMapper) {
        super(ToolBase.builder()
                .name(TOOL_NAME)
                .description("Validate screening_result_file_ref against the completed ExecuteCustomerScreening "
                        + "SHA-256 fingerprint, load all verified customers from disk, enforce per-session "
                        + "idempotency, and persist the patrol report and customer list.")
                .inputSchema(buildInputSchema())
                .readOnly(false)
                .concurrencySafe(false));
        this.newsPatrolService = newsPatrolService;
        this.asyncServiceJobRepository = asyncServiceJobRepository;
        this.patrolReportMapper = patrolReportMapper;
    }

    /** 构建 SavePatrolReport 工具的 JSON Schema 入参定义。 */
    private static Map<String, Object> buildInputSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("report_title", Map.of(
                "type", "string",
                "description", "Patrol analysis report title."));
        properties.put("report_summary", Map.of(
                "type", "string",
                "description", "Plain-text patrol summary (required, non-empty, <= 300 characters)."));
        properties.put("report_markdown", Map.of(
                "type", "string",
                "description", "Three-section Markdown analysis summary body."));
        properties.put("warning_date", Map.of(
                "type", "string",
                "description", "Warning date in yyyy-MM-dd format."));
        properties.put("source_batch_no", Map.of(
                "type", "string",
                "description", "Optional source batch number."));
        properties.put("screening_result_file_ref", Map.of(
                "type", "string",
                "description", "Relative path to the screening result JSON (e.g. work/screening_result.json)."));
        return Map.of(
                "type", "object",
                "properties", properties,
                "required", List.of(
                        "report_title",
                        "report_summary",
                        "report_markdown",
                        "warning_date",
                        "screening_result_file_ref"));
    }

    /** 【响应式工具回调】校验参数、防重、校对 SHA-256 并从磁盘全量读取客户名单落库。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        String callId = parameter.getToolUseBlock().getId();
        RuntimeExecutionContext context = parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        if (context == null || StrUtil.isBlank(context.sessionId()) || context.objectMapper() == null) {
            return Mono.just(ToolResultBlock.error("运行时上下文缺失，无法执行排查报表落库。")
                    .withIdAndName(callId, getName()));
        }
        ObjectMapper mapper = context.objectMapper();
        Map<String, Object> input = parameter.getInput() == null ? Map.of() : parameter.getInput();

        String reportTitle = text(input, "report_title");
        String reportSummary = text(input, "report_summary");
        String reportMarkdown = text(input, "report_markdown");
        String warningDateText = text(input, "warning_date");
        String sourceBatchNo = text(input, "source_batch_no");
        String fileRef = text(input, "screening_result_file_ref");

        String paramError = validateParams(reportTitle, reportSummary, reportMarkdown, warningDateText, fileRef);
        if (paramError != null) {
            return Mono.just(errorJson(mapper, callId, "invalid_params", paramError));
        }
        LocalDate warningDate = parseWarningDate(warningDateText);
        if (warningDate == null) {
            return Mono.just(errorJson(mapper, callId, "invalid_warning_date",
                    "warning_date 格式非法，必须为 yyyy-MM-dd：" + warningDateText));
        }

        String sessionId = context.sessionId().trim();
        JngAsyncServiceJobEntity completedJob = asyncServiceJobRepository.findLatestCompleted(
                sessionId, ExecuteCustomerScreeningJobHandler.TOOL_NAME);
        if (completedJob == null || StrUtil.isBlank(completedJob.getResultSha256())) {
            log.warn("[save-patrol-report] 缺少已完成排查作业，拒绝落库 sessionId={}", sessionId);
            return Mono.just(errorJson(mapper, callId, "missing_screening_job",
                    "未找到当前会话已完成的 ExecuteCustomerScreening 排查作业记录，禁止落库。"));
        }

        ResolvedArtifact artifact;
        try {
            artifact = StageArtifactResolver.verifyAndReadBySha256(
                    context.taskWorkDir(),
                    context.sandboxWorkspaceRoot(),
                    fileRef,
                    completedJob.getResultSha256().trim(),
                    mapper);
        } catch (StageArtifactException ex) {
            log.warn("[save-patrol-report] 排查文件校验失败 sessionId={} ref={} err={}",
                    sessionId, fileRef, ex.getMessage());
            return Mono.just(errorJson(mapper, callId, "screening_artifact_verification_failed",
                    ex.getMessage()));
        }

        ParsedScreeningRecords parsed;
        try {
            parsed = parseRecords(artifact.json());
        } catch (IllegalArgumentException ex) {
            return Mono.just(errorJson(mapper, callId, "invalid_screening_result", ex.getMessage()));
        }

        BsgNewsPatrolReportEntity existingReport = findExistingReportBySession(sessionId);
        if (existingReport != null) {
            String existingUid = existingReport.getUid();
            LocalDate existingWarningDate = existingReport.getWarningDate() != null
                    ? existingReport.getWarningDate()
                    : warningDate;
            Map<String, Object> idempotentReceipt = new LinkedHashMap<>();
            idempotentReceipt.put("saveStatus", "已存在（幂等复用）");
            idempotentReceipt.put("alreadySaved", true);
            idempotentReceipt.put("uid", existingUid);
            idempotentReceipt.put("customerCount", parsed.customers().size());
            idempotentReceipt.put("totalUsedAmt", parsed.totalUsedAmt());
            idempotentReceipt.put("warningDate", existingWarningDate.format(WARNING_DATE_FORMATTER));
            log.info("[save-patrol-report] 命中同会话幂等复用，跳过重复写库 sessionId={} uid={}",
                    sessionId, existingUid);
            return Mono.just(jsonResult(mapper, callId, idempotentReceipt, ToolResultState.SUCCESS));
        }

        NewsPatrolReportCreateRequest request = NewsPatrolReportCreateRequest.builder()
                .sessionId(sessionId)
                .reportTitle(reportTitle)
                .reportSummary(reportSummary)
                .reportMarkdown(reportMarkdown)
                .warningDate(warningDate)
                .sourceBatchNo(sourceBatchNo.isEmpty() ? null : sourceBatchNo)
                .customers(parsed.customers())
                .build();

        try {
            String uid = newsPatrolService.saveData(request);
            Map<String, Object> receipt = new LinkedHashMap<>();
            receipt.put("saveStatus", "成功");
            receipt.put("uid", uid);
            receipt.put("customerCount", parsed.customers().size());
            receipt.put("totalUsedAmt", parsed.totalUsedAmt());
            receipt.put("warningDate", warningDate.format(WARNING_DATE_FORMATTER));
            log.info("[save-patrol-report] 排查报表落库成功 sessionId={} uid={} customerCount={} totalUsedAmt={}",
                    sessionId, uid, parsed.customers().size(), parsed.totalUsedAmt());
            return Mono.just(jsonResult(mapper, callId, receipt, ToolResultState.SUCCESS));
        } catch (Exception ex) {
            log.warn("[save-patrol-report] 排查报表落库失败 sessionId={} err={}", sessionId, ex.getMessage());
            return Mono.just(errorJson(mapper, callId, "save_failed",
                    "排查报表落库失败：" + (StrUtil.isBlank(ex.getMessage())
                            ? ex.getClass().getSimpleName() : ex.getMessage())));
        }
    }

    /** 【响应式权限回调】受控平台内置落库工具无需人工审批弹窗，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(Map<String, Object> input, PermissionContextState state) {
        return Mono.just(PermissionDecision.allow("Controlled platform patrol report save tool"));
    }

    /** 校验必填入参及 report_summary 字数上限。 */
    private String validateParams(
            String reportTitle,
            String reportSummary,
            String reportMarkdown,
            String warningDateText,
            String fileRef) {
        if (reportTitle.isEmpty()) {
            return "report_title 不能为空。";
        }
        if (reportSummary.isEmpty()) {
            return "report_summary 不能为空。";
        }
        if (reportSummary.length() > MAX_SUMMARY_LENGTH) {
            return "report_summary 长度超出限制（当前 " + reportSummary.length()
                    + " 字，上限 " + MAX_SUMMARY_LENGTH + " 字）。";
        }
        if (reportMarkdown.isEmpty()) {
            return "report_markdown 不能为空。";
        }
        if (warningDateText.isEmpty()) {
            return "warning_date 不能为空。";
        }
        if (fileRef.isEmpty()) {
            return "screening_result_file_ref 不能为空。";
        }
        return null;
    }

    /** 严格按 yyyy-MM-dd 解析预警日期，非法格式返回 null。 */
    private LocalDate parseWarningDate(String value) {
        try {
            return LocalDate.parse(value, WARNING_DATE_FORMATTER);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    /** 查询指定会话是否已存在落库排查报表记录（用于幂等防重）。 */
    private BsgNewsPatrolReportEntity findExistingReportBySession(String sessionId) {
        return patrolReportMapper.selectOne(new LambdaQueryWrapper<BsgNewsPatrolReportEntity>()
                .eq(BsgNewsPatrolReportEntity::getSessionId, sessionId)
                .orderByDesc(BsgNewsPatrolReportEntity::getId)
                .last("LIMIT 1"));
    }

    /** 从校验通过的排查结果 JSON 解析全部去重客户明细并汇总用信金额。 */
    private ParsedScreeningRecords parseRecords(JsonNode root) {
        JsonNode recordsNode = root.path("records");
        if (recordsNode.isMissingNode() || recordsNode.isNull()) {
            return new ParsedScreeningRecords(List.of(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        if (!recordsNode.isArray()) {
            throw new IllegalArgumentException("排查结果文件中的 records 字段必须是 JSON 数组。");
        }
        Map<String, NewsPatrolCustomerItem> deduped = new LinkedHashMap<>();
        BigDecimal totalUsedAmt = BigDecimal.ZERO;
        for (JsonNode item : recordsNode) {
            if (item == null || !item.isObject()) {
                continue;
            }
            String custNo = firstNonBlank(jsonText(item, "cust_no"), jsonText(item, "custNo"));
            if (custNo.isEmpty() || deduped.containsKey(custNo)) {
                continue;
            }
            String conductionType = firstNonBlank(
                    jsonText(item, "conduction_type"), jsonText(item, "conductionType"), "传导");
            String relationDesc = firstNonBlank(
                    jsonText(item, "relation_desc"), jsonText(item, "relationDesc"));
            String conductionPath = firstNonBlank(
                    jsonText(item, "conduction_path"), jsonText(item, "conductionPath"));
            deduped.put(custNo, NewsPatrolCustomerItem.builder()
                    .customerCode(custNo)
                    .conductionType(conductionType)
                    .relationDesc(relationDesc.isEmpty() ? null : relationDesc)
                    .conductionPath(conductionPath.isEmpty() ? null : conductionPath)
                    .build());
            BigDecimal usedAmt = extractDecimal(item, "used_amt", "usedAmt");
            if (usedAmt != null) {
                totalUsedAmt = totalUsedAmt.add(usedAmt);
            }
        }
        return new ParsedScreeningRecords(
                new ArrayList<>(deduped.values()),
                totalUsedAmt.setScale(2, RoundingMode.HALF_UP));
    }

    /** 从 JSON 节点提取 BigDecimal 金额字段，兼容数值与字符串。 */
    private BigDecimal extractDecimal(JsonNode node, String primaryField, String fallbackField) {
        JsonNode val = node.get(primaryField);
        if (val == null || val.isNull()) {
            val = node.get(fallbackField);
        }
        if (val == null || val.isNull()) {
            return null;
        }
        if (val.isNumber()) {
            return val.decimalValue();
        }
        String raw = val.asText("").trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 构造结构化失败回执并标记工具状态为 ERROR。 */
    private ToolResultBlock errorJson(ObjectMapper mapper, String callId, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("saveStatus", "失败");
        body.put("code", code);
        body.put("message", message);
        return jsonResult(mapper, callId, body, ToolResultState.ERROR);
    }

    /** 序列化结构化回执为 ToolResultBlock。 */
    private ToolResultBlock jsonResult(
            ObjectMapper mapper, String callId, Map<String, Object> body, ToolResultState state) {
        try {
            return ToolResultBlock.text(mapper.writeValueAsString(body))
                    .withIdAndName(callId, getName())
                    .withState(state);
        } catch (JsonProcessingException ex) {
            return ToolResultBlock.error("序列化 SavePatrolReport 回执失败。")
                    .withIdAndName(callId, getName());
        }
    }

    /** 读取入参中的字符串值并去首尾空白。 */
    private static String text(Map<String, Object> input, String key) {
        Object val = input.get(key);
        return val == null ? "" : String.valueOf(val).trim();
    }

    /** 读取 JSON 对象的文本字段并去首尾空白。 */
    private static String jsonText(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return child == null || child.isNull() ? "" : child.asText("").trim();
    }

    /** 返回首个非空白字符串，全部为空时返回空串。 */
    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value.trim();
            }
        }
        return "";
    }

    /** 解析后的客户落库列表与精确用信总额。 */
    private record ParsedScreeningRecords(List<NewsPatrolCustomerItem> customers, BigDecimal totalUsedAmt) {}
}
