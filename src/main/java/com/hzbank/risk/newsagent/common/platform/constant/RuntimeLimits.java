package com.hzbank.risk.newsagent.common.platform.constant;

/** RuntimeLimits 的默认参数与边界值。 */
public final class RuntimeLimits {

    /** 创建业务对象并返回处理结果。 */
    private RuntimeLimits() {}

    /** mcp keep alive seconds。 */
    public static final int MCP_KEEP_ALIVE_SECONDS = 15;

    /** max mcp timeout seconds。 */
    public static final int MAX_MCP_TIMEOUT_SECONDS = 300;

    /** default data timeout seconds。 */
    public static final int DEFAULT_DATA_TIMEOUT_SECONDS = 20;

    /** default mcp timeout seconds。 */
    public static final int DEFAULT_MCP_TIMEOUT_SECONDS = 30;

    /** default tool timeout seconds。 */
    public static final double DEFAULT_TOOL_TIMEOUT_SECONDS = 30.0;

    /** max agent iterations。 */
    public static final int MAX_AGENT_ITERATIONS = 100;

    /** default agent iterations。 */
    public static final int DEFAULT_AGENT_ITERATIONS = 10;

    /** executor shutdown seconds。 */
    public static final int EXECUTOR_SHUTDOWN_SECONDS = 30;

    /** default workers。 */
    public static final int DEFAULT_WORKERS = 4;

    /** default queue capacity。 */
    public static final int DEFAULT_QUEUE_CAPACITY = 32;

    /** default lease seconds（保守策略：5 分钟未续租判定为僵尸任务）。 */
    public static final int DEFAULT_LEASE_SECONDS = 300;

    /** heartbeat shutdown seconds。 */
    public static final int HEARTBEAT_SHUTDOWN_SECONDS = 10;

    /** millis per second。 */
    public static final int MILLIS_PER_SECOND = 1000;

    /** max heartbeat interval seconds（每 10 秒心跳续租并感知跨副本停止）。 */
    public static final int MAX_HEARTBEAT_INTERVAL_SECONDS = 10;

    /** heartbeat lease divisor。 */
    public static final int HEARTBEAT_LEASE_DIVISOR = 3;

    /** default model iterations。 */
    public static final int DEFAULT_MODEL_ITERATIONS = 100;

    /** model timeout seconds。 */
    public static final int MODEL_TIMEOUT_SECONDS = 300;

    /** max workflow stages。 */
    public static final int MAX_WORKFLOW_STAGES = 50;

    /** min model timeout seconds。 */
    public static final long MIN_MODEL_TIMEOUT_SECONDS = 20L;

    /** builder temperature。 */
    public static final double BUILDER_TEMPERATURE = 0.2;

    /** max readiness percent。 */
    public static final int MAX_READINESS_PERCENT = 100;

    /** min builder iterations。 */
    public static final int MIN_BUILDER_ITERATIONS = 10;

    /** draft ready percent。 */
    public static final int DRAFT_READY_PERCENT = 85;

    /** default builder iterations。 */
    public static final int DEFAULT_BUILDER_ITERATIONS = 20;

    /** max error characters。 */
    public static final int MAX_ERROR_CHARACTERS = 8000;
}
