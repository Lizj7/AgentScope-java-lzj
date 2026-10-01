package com.agentscope.platform.config;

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

    private String projectRoot = "../AgentScope_project";

    private String legacyPythonExecutable = "../AgentScope_project/.venv/bin/python";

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

    public String getProjectRoot() {
        return projectRoot;
    }

    public void setProjectRoot(String projectRoot) {
        this.projectRoot = projectRoot;
    }

    public String getLegacyPythonExecutable() {
        return legacyPythonExecutable;
    }

    public void setLegacyPythonExecutable(String legacyPythonExecutable) {
        this.legacyPythonExecutable = legacyPythonExecutable;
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
