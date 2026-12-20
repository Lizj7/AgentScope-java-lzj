package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.domain.platform.CutoverMode;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** PlatformProperties 环境配置绑定对象，敏感配置通过环境变量注入。 */

@Data
@Component
@ConfigurationProperties(prefix = "platform")
public class PlatformProperties {

    private String databaseName = "agentscope_platform";

    private String llmApiKey = "";

    private String llmBaseUrl = "";

    private String llmModel = "";

    private String llmModels = "";

    /** 独立外部作业线程池容量。 */
    private int asyncJobCorePoolSize = 4;
    private int asyncJobMaxPoolSize = 8;

    private int runtimeWorkers = RuntimeLimits.DEFAULT_WORKERS;

    private int runtimeQueueCapacity = RuntimeLimits.DEFAULT_QUEUE_CAPACITY;

    private int runtimeLeaseSeconds = RuntimeLimits.DEFAULT_LEASE_SECONDS;

    /** 僵尸任务与孤儿沙箱定时巡检间隔毫秒数（默认 60 秒）。 */
    private long runtimeRecoveryIntervalMs = 60_000L;

    /** 数据清理保留天数，超过该天数的 session/run/event/NAS tmp 将被清理。 */
    private int dataCleanupRetentionDays = 15;

    /** 受控工作流权限上下文中默认自动放行的 MCP / 平台受控写工具名列表（替代运行时硬编码）。 */
    private java.util.List<String> runtimeAutoAllowTools =
            new java.util.ArrayList<>(java.util.List.of("news_save_data", "SavePatrolReport"));

    /** 受控工作流在阶段切换后仅向模型提供上游摘要和当前阶段历史。 */
    private boolean stageContextEnabled = true;

    /** 所有上游阶段内联 data 的共享字符预算，完整产物可通过 ReadStageResult 分页读取。 */
    private int stageContextDataChars = 6000;

    /** 受控任务的阶段内预算检查独立于跨阶段摘要开关。 */
    private boolean stageBudgetEnabled = true;

    /** 按实际网关模型名配置。未知窗口仅按软目标压缩，不拒绝请求。 */
    private java.util.Map<String, ModelBudget> stageModelBudgets = new java.util.LinkedHashMap<>();

    /** 预留模型输出空间，窗口和预留值必须来自对应的网关配置。 */
    public record ModelBudget(int windowTokens, int reserveTokens) {
        /** 拒绝不完整或没有输入空间的配置。 */
        public ModelBudget {
            if (reserveTokens <= 0 || reserveTokens >= windowTokens) {
                throw new IllegalArgumentException("Expected 0 < reserve-tokens < window-tokens");
            }
        }
    }

    /** 是否启用大工具结果自动落盘至任务工作区 work/tool_results/ 与渐进分页/台账核对能力。 */
    private boolean toolOffloadEnabled = true;

    /** 工具返回原始字符数超过此阈值时触发自动落盘卸载。 */
    private int toolOffloadMaxChars = 6000;

    /** 工具返回 JSON 数组元素数超过此阈值时触发自动落盘卸载。 */
    private int toolOffloadMaxArrayItems = 15;

    /** 卸载摘要中保留的前置样例条数。 */
    private int toolOffloadPreviewItems = 5;

    /** 可选 LLM 确定性采样种子（非空时透传给兼容网关）。 */
    private Long llmSeed;

    private String applicationRoot = ".";

    private String applicationJar = "target/agentscope-platform-java-0.1.0-SNAPSHOT.jar";

    private CutoverMode cutoverMode = CutoverMode.DRAIN;

    private boolean cutoverEnforceReadiness = true;

    private boolean cutoverDatabaseBackupVerified;

    private boolean cutoverDataBackupVerified;

    private boolean cutoverShadowVerified;

    private boolean cutoverLegacyRoutingVerified;

    private boolean cutoverSecurityVerified;

    private boolean legacyWorkerEnabled;

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmApiKey() {
        // A custom endpoint must never inherit the credential for a different provider.
        return hasText(llmBaseUrl) || hasText(llmApiKey) ? llmApiKey : "";
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmBaseUrl() {
        return hasText(llmBaseUrl) ? llmBaseUrl.strip() : "";
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmModel() {
        return hasText(llmModel) ? llmModel.strip() : "";
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmFormat() {
        return "openai";
    }

    /** 读取当前对象的配置或业务属性。 */
    public java.util.List<String> getAvailableModels() {
        java.util.LinkedHashSet<String> models = new java.util.LinkedHashSet<>();
        models.add(getLlmModel());
        if (hasText(llmModels)) {
            java.util.Arrays.stream(llmModels.split(","))
                    .map(String::strip)
                    .filter(value -> !value.isEmpty())
                    .forEach(models::add);
        }
        return java.util.List.copyOf(models);
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isModelConfigured() {
        return hasText(getLlmApiKey());
    }

    /** 处理 hasText 对应的业务逻辑。 */
    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** 转换为目标业务数据格式。 */
    @Override
    public String toString() {
        return "PlatformProperties{databaseName='"
                + databaseName
                + '}';
    }
}
