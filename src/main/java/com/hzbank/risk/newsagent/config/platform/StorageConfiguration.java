package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.storage.SkillObjectStorage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 统一装配 Skill 资源读取器，仅依赖 NAS 读盘逻辑。 */
@Configuration(proxyBeanMethods = false)
public class StorageConfiguration {

    /** 创建 NAS 资源读取器 Bean。 */
    @Bean
    public SkillObjectStorage skillObjectStorage() {
        return new SkillObjectStorage();
    }
}
