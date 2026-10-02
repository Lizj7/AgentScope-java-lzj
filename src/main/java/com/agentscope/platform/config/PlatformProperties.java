package com.agentscope.platform.config;

import com.agentscope.platform.domain.CutoverMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "platform")
public class PlatformProperties {

    private String databaseName = "agentscope_platform";

    private String deepseekApiKey = "";

    private String deepseekBaseUrl = "https://api.deepseek.com";

    private String deepseekModel = "deepseek-chat";

    private int runtimeWorkers = 4;

    private int runtimeQueueCapacity = 32;

    private int runtimeLeaseSeconds = 900;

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

    public String getDatabaseName() {
        return databaseName;
    }

    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    public void setDeepseekApiKey(String deepseekApiKey) {
        this.deepseekApiKey = deepseekApiKey;
    }

    public String getDeepseekApiKey() {
        return deepseekApiKey;
    }

    public String getDeepseekBaseUrl() {
        return deepseekBaseUrl;
    }

    public void setDeepseekBaseUrl(String deepseekBaseUrl) {
        this.deepseekBaseUrl = deepseekBaseUrl;
    }

    public String getDeepseekModel() {
        return deepseekModel;
    }

    public void setDeepseekModel(String deepseekModel) {
        this.deepseekModel = deepseekModel;
    }

    public int getRuntimeWorkers() {
        return runtimeWorkers;
    }

    public void setRuntimeWorkers(int runtimeWorkers) {
        this.runtimeWorkers = runtimeWorkers;
    }

    public int getRuntimeQueueCapacity() {
        return runtimeQueueCapacity;
    }

    public void setRuntimeQueueCapacity(int runtimeQueueCapacity) {
        this.runtimeQueueCapacity = runtimeQueueCapacity;
    }

    public int getRuntimeLeaseSeconds() {
        return runtimeLeaseSeconds;
    }

    public void setRuntimeLeaseSeconds(int runtimeLeaseSeconds) {
        this.runtimeLeaseSeconds = runtimeLeaseSeconds;
    }

    public String getSkillCacheRoot() {
        return skillCacheRoot;
    }

    public void setSkillCacheRoot(String skillCacheRoot) {
        this.skillCacheRoot = skillCacheRoot;
    }

    public String getRuntimeRunRoot() {
        return runtimeRunRoot;
    }

    public void setRuntimeRunRoot(String runtimeRunRoot) {
        this.runtimeRunRoot = runtimeRunRoot;
    }

    public String getApplicationRoot() {
        return applicationRoot;
    }

    public void setApplicationRoot(String applicationRoot) {
        this.applicationRoot = applicationRoot;
    }

    public String getApplicationJar() {
        return applicationJar;
    }

    public void setApplicationJar(String applicationJar) {
        this.applicationJar = applicationJar;
    }

    public CutoverMode getCutoverMode() {
        return cutoverMode;
    }

    public void setCutoverMode(CutoverMode cutoverMode) {
        this.cutoverMode = cutoverMode;
    }

    public boolean isCutoverEnforceReadiness() {
        return cutoverEnforceReadiness;
    }

    public void setCutoverEnforceReadiness(boolean cutoverEnforceReadiness) {
        this.cutoverEnforceReadiness = cutoverEnforceReadiness;
    }

    public boolean isCutoverDatabaseBackupVerified() {
        return cutoverDatabaseBackupVerified;
    }

    public void setCutoverDatabaseBackupVerified(boolean cutoverDatabaseBackupVerified) {
        this.cutoverDatabaseBackupVerified = cutoverDatabaseBackupVerified;
    }

    public boolean isCutoverDataBackupVerified() {
        return cutoverDataBackupVerified;
    }

    public void setCutoverDataBackupVerified(boolean cutoverDataBackupVerified) {
        this.cutoverDataBackupVerified = cutoverDataBackupVerified;
    }

    public boolean isCutoverShadowVerified() {
        return cutoverShadowVerified;
    }

    public void setCutoverShadowVerified(boolean cutoverShadowVerified) {
        this.cutoverShadowVerified = cutoverShadowVerified;
    }

    public boolean isCutoverLegacyRoutingVerified() {
        return cutoverLegacyRoutingVerified;
    }

    public void setCutoverLegacyRoutingVerified(boolean cutoverLegacyRoutingVerified) {
        this.cutoverLegacyRoutingVerified = cutoverLegacyRoutingVerified;
    }

    public boolean isCutoverSecurityVerified() {
        return cutoverSecurityVerified;
    }

    public void setCutoverSecurityVerified(boolean cutoverSecurityVerified) {
        this.cutoverSecurityVerified = cutoverSecurityVerified;
    }

    public boolean isLegacyWorkerEnabled() {
        return legacyWorkerEnabled;
    }

    public void setLegacyWorkerEnabled(boolean legacyWorkerEnabled) {
        this.legacyWorkerEnabled = legacyWorkerEnabled;
    }

    public boolean isDeepseekConfigured() {
        return deepseekApiKey != null && !deepseekApiKey.isBlank();
    }

    @Override
    public String toString() {
        return "PlatformProperties{databaseName='" + databaseName + "', deepseekConfigured="
                + isDeepseekConfigured() + '}';
    }
}
