package com.agentscope.platform.common.constant;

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

    /** running 协议状态。 */
    public static final String RUNNING = "running";

    /** waiting_human 协议状态。 */
    public static final String WAITING_HUMAN = "waiting_human";

    /** succeeded 协议状态。 */
    public static final String SUCCEEDED = "succeeded";

    /** failed 协议状态。 */
    public static final String FAILED = "failed";

    /** completed 协议状态。 */
    public static final String COMPLETED = "completed";
}
