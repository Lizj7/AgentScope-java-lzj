package com.hzbank.risk.newsagent.config.platform;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 主子智能体（Super-Agent / Claw 模式）与三级并发限流配置。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "platform.supervisor")
public class SupervisorProperties {

    /** 是否启用主子智能体统一入口（开启后不再走前置硬路由，由主智能体自主决策与调度子智能体）。 */
    private boolean enabled = true;

    /** 主智能体默认温度。 */
    private double temperature = 0.3;

    /** 主智能体单轮最大 ReAct 工具迭代次数。 */
    private int maxIterations = 12;

    /** 注入主智能体的对话历史最大保留消息条数。 */
    private int historyWindowMessages = 20;

    /** 允许主智能体派发的子智能体 ID 或名称白名单（为空时允许所有非通用类 ACTIVE 智能体）。 */
    private List<String> allowedSubagents = new ArrayList<>();

    /** 是否为主智能体开启基础联网检索能力（优先复用外网 ext_web_search）。 */
    private boolean webSearchEnabled = true;

    /** 是否为主智能体开启 AIGC 风险问答能力（调用中间站 AIGCQ006 SSE 长连接，默认关闭需显式开启）。 */
    private boolean riskQaEnabled = true;

    /**
     * 主智能体系统提示词对应的数据库 SKILL 名称（存于 {@code pmg_skill}/{@code pmg_skill_version}）；
     * 每轮动态读取最新已发布版本，支持在 SKILL 工作台直接修改生效，数据库缺失时回退至 classpath 兜底模板。
     */
    private String systemPromptSkillName = "supervisor-system-prompt";

    /** 三级并发限流与排队配置。 */
    private Concurrency concurrency = new Concurrency();

    /** 三级并发限流与排队参数。 */
    @Getter
    @Setter
    public static class Concurrency {

        /** 单个对话同时处于 running 状态的活跃子任务上限。 */
        private int perConversation = 2;

        /** 单个操作员（operNo）跨对话同时处于 running 状态的活跃子任务上限。 */
        private int perOperator = 4;

        /** 平台全局同时处于 running 状态的活跃子任务上限（K8s 3 副本默认 12）。 */
        private int globalMax = 12;

        /** 定时兜底扫描 queued 队列的间隔毫秒数。 */
        private long pollIntervalMs = 5000L;
    }
}
