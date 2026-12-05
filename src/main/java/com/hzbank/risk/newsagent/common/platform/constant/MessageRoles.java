package com.hzbank.risk.newsagent.common.platform.constant;

/** 统一维护 MessageRoles 协议取值。 */
public final class MessageRoles {

    /** 创建业务对象并返回处理结果。 */
    private MessageRoles() {}

    /** user 协议状态。 */
    public static final String USER = "user";

    /** assistant 协议状态。 */
    public static final String ASSISTANT = "assistant";

    /** system 协议状态。 */
    public static final String SYSTEM = "system";

    /** tool 协议状态。 */
    public static final String TOOL = "tool";
}
