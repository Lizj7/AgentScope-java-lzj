package com.hzbank.risk.newsagent.common.platform.constant;

/** 统一维护 RecordStatus 协议取值。 */
public final class RecordStatus {

    /** 创建业务对象并返回处理结果。 */
    private RecordStatus() {}

    /** active 协议状态。 */
    public static final String ACTIVE = "active";

    /** deleted 协议状态。 */
    public static final String DELETED = "deleted";

    /** draft 协议状态。 */
    public static final String DRAFT = "draft";

    /** published 协议状态。 */
    public static final String PUBLISHED = "published";

    /** pending 协议状态。 */
    public static final String PENDING = "pending";

    /** queued 协议状态：并发配额已满，进入持久化排队等待槽位释放。 */
    public static final String QUEUED = "queued";

    /** running 协议状态。 */
    public static final String RUNNING = "running";

    /** 异步外部服务挂起，释放模型并发槽。 */
    public static final String WAITING_ASYNC_JOB = "waiting_async_job";

    /** waiting_human 协议状态。 */
    public static final String WAITING_HUMAN = "waiting_human";

    /** succeeded 协议状态。 */
    public static final String SUCCEEDED = "succeeded";

    /** failed 协议状态。 */
    public static final String FAILED = "failed";

    /** stopped 协议状态：用户手动停止。 */
    public static final String STOPPED = "stopped";

    /** cancelled 协议状态：由主智能体或用户取消（含排队中取消）。 */
    public static final String CANCELLED = "cancelled";

    /** completed 协议状态。 */
    public static final String COMPLETED = "completed";
}
