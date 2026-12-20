package com.hzbank.risk.newsagent.config.platform;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 阶段四客户排查流水线配置属性，绑定前缀 {@code platform.screening}。 */
@Data
@Component
@ConfigurationProperties(prefix = "platform.screening")
public class ScreeningProperties {

    /** 单任务内部外部接口（Lucene / 关联图谱）有界并发数。 */
    private int perTaskConcurrency = 3;

    /** 渠道 B 行业命中客户是否进入渠道 C 上下游拓展。 */
    private boolean expandIndustryCustomersInUpdown = true;

    /** 渠道 B 行业命中客户是否进入渠道 D 关联图谱扩围（默认关闭，随时可开）。 */
    private boolean expandIndustryCustomersInAtlas = false;

    /** 渠道 C 无客户号的关联企业是否按企业名反查客户号。 */
    private boolean enableUpdownNameReverseLookup = true;

    /** 单次远端 Lucene 或关联图谱调用的超时保护毫秒数。 */
    private long singleCallTimeoutMs = 30_000L;

    /** 回传给模型的精简摘要代表客户样例条数上限。 */
    private int previewSampleLimit = 15;
}
