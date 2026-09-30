package com.agentscope.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "platform")
public class PlatformProperties {

    private String databaseName = "agentscope_platform";

    private String deepseekApiKey = "";

    public String getDatabaseName() {
        return databaseName;
    }

    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    public void setDeepseekApiKey(String deepseekApiKey) {
        this.deepseekApiKey = deepseekApiKey;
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
