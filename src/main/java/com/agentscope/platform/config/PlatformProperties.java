package com.agentscope.platform.config;

import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.domain.CutoverMode;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** PlatformProperties 环境配置绑定对象，敏感配置通过环境变量注入。 */
@ConfigurationProperties(prefix = "platform")
public class PlatformProperties {

    private String databaseName = "agentscope_platform";

    private String deepseekApiKey = "";

    private String deepseekBaseUrl = "https://api.deepseek.com";

    private String deepseekModel = "deepseek-chat";

    private String llmApiKey = "";

    private String llmBaseUrl = "";

    private String llmModel = "";

    private String llmModels = "";

    private List<String> superAgentSubagentIds = List.of();

    private int runtimeWorkers = RuntimeLimits.DEFAULT_WORKERS;

    private int runtimeQueueCapacity = RuntimeLimits.DEFAULT_QUEUE_CAPACITY;

    private int runtimeLeaseSeconds = RuntimeLimits.DEFAULT_LEASE_SECONDS;

    private String skillCacheRoot = "data/skill-cache";

    private String runtimeRunRoot = "data/runtime-runs";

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
    public String getDatabaseName() {
        return databaseName;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setDeepseekApiKey(String deepseekApiKey) {
        this.deepseekApiKey = deepseekApiKey;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getDeepseekApiKey() {
        return deepseekApiKey;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getDeepseekBaseUrl() {
        return deepseekBaseUrl;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setDeepseekBaseUrl(String deepseekBaseUrl) {
        this.deepseekBaseUrl = deepseekBaseUrl;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getDeepseekModel() {
        return deepseekModel;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setDeepseekModel(String deepseekModel) {
        this.deepseekModel = deepseekModel;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmApiKey() {
        // A custom endpoint must never inherit the credential for a different provider.
        return hasText(llmBaseUrl) || hasText(llmApiKey) ? llmApiKey : deepseekApiKey;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setLlmApiKey(String value) {
        llmApiKey = value;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmBaseUrl() {
        return hasText(llmBaseUrl) ? llmBaseUrl.strip() : deepseekBaseUrl;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setLlmBaseUrl(String value) {
        llmBaseUrl = value;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmModel() {
        return hasText(llmModel) ? llmModel.strip() : deepseekModel;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setLlmModel(String value) {
        llmModel = value;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmFormat() {
        return "openai";
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setLlmModels(String value) {
        llmModels = value;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getLlmModels() {
        return llmModels;
    }

    /** 读取主智能体可派发的智能体 ID。 */
    public List<String> getSuperAgentSubagentIds() {
        return superAgentSubagentIds;
    }

    /** 绑定部署环境配置的子智能体名单。 */
    public void setSuperAgentSubagentIds(List<String> ids) {
        superAgentSubagentIds = List.copyOf(ids);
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

    /** 读取当前对象的配置或业务属性。 */
    public int getRuntimeWorkers() {
        return runtimeWorkers;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setRuntimeWorkers(int runtimeWorkers) {
        this.runtimeWorkers = runtimeWorkers;
    }

    /** 读取当前对象的配置或业务属性。 */
    public int getRuntimeQueueCapacity() {
        return runtimeQueueCapacity;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setRuntimeQueueCapacity(int runtimeQueueCapacity) {
        this.runtimeQueueCapacity = runtimeQueueCapacity;
    }

    /** 读取当前对象的配置或业务属性。 */
    public int getRuntimeLeaseSeconds() {
        return runtimeLeaseSeconds;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setRuntimeLeaseSeconds(int runtimeLeaseSeconds) {
        this.runtimeLeaseSeconds = runtimeLeaseSeconds;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getSkillCacheRoot() {
        return skillCacheRoot;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setSkillCacheRoot(String skillCacheRoot) {
        this.skillCacheRoot = skillCacheRoot;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getRuntimeRunRoot() {
        return runtimeRunRoot;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setRuntimeRunRoot(String runtimeRunRoot) {
        this.runtimeRunRoot = runtimeRunRoot;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getApplicationRoot() {
        return applicationRoot;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setApplicationRoot(String applicationRoot) {
        this.applicationRoot = applicationRoot;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getApplicationJar() {
        return applicationJar;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setApplicationJar(String applicationJar) {
        this.applicationJar = applicationJar;
    }

    /** 读取当前对象的配置或业务属性。 */
    public CutoverMode getCutoverMode() {
        return cutoverMode;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverMode(CutoverMode cutoverMode) {
        this.cutoverMode = cutoverMode;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverEnforceReadiness() {
        return cutoverEnforceReadiness;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverEnforceReadiness(boolean cutoverEnforceReadiness) {
        this.cutoverEnforceReadiness = cutoverEnforceReadiness;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverDatabaseBackupVerified() {
        return cutoverDatabaseBackupVerified;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverDatabaseBackupVerified(boolean cutoverDatabaseBackupVerified) {
        this.cutoverDatabaseBackupVerified = cutoverDatabaseBackupVerified;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverDataBackupVerified() {
        return cutoverDataBackupVerified;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverDataBackupVerified(boolean cutoverDataBackupVerified) {
        this.cutoverDataBackupVerified = cutoverDataBackupVerified;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverShadowVerified() {
        return cutoverShadowVerified;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverShadowVerified(boolean cutoverShadowVerified) {
        this.cutoverShadowVerified = cutoverShadowVerified;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverLegacyRoutingVerified() {
        return cutoverLegacyRoutingVerified;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverLegacyRoutingVerified(boolean cutoverLegacyRoutingVerified) {
        this.cutoverLegacyRoutingVerified = cutoverLegacyRoutingVerified;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isCutoverSecurityVerified() {
        return cutoverSecurityVerified;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCutoverSecurityVerified(boolean cutoverSecurityVerified) {
        this.cutoverSecurityVerified = cutoverSecurityVerified;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isLegacyWorkerEnabled() {
        return legacyWorkerEnabled;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setLegacyWorkerEnabled(boolean legacyWorkerEnabled) {
        this.legacyWorkerEnabled = legacyWorkerEnabled;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isDeepseekConfigured() {
        return deepseekApiKey != null && !deepseekApiKey.isBlank();
    }

    /** 转换为目标业务数据格式。 */
    @Override
    public String toString() {
        return "PlatformProperties{databaseName='"
                + databaseName
                + "', deepseekConfigured="
                + isDeepseekConfigured()
                + '}';
    }
}
