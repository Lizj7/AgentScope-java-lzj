package com.hzbank.risk.newsagent.common.platform.constant;

/** 新任务准入未通过时的对话引导和公开能力答复。 */
public final class IntakeMessages {

    /** 无具体任务。 */
    public static final String GUIDANCE = "您好！请告诉我您需要处理的具体问题、任务对象或期望的结果。";

    /** 缺少目标智能体的公开说明。 */
    public static final String UNDOCUMENTED = "目前没有可用于回答这个问题的公开能力说明。您可以补充具体需求。";

    /** 未指定目标。 */
    public static final String SELECT_AGENT = "请用 @ 指定想了解的智能体，我可以根据它的公开说明介绍能力和支持范围。";

    /** 原样引用已发布智能体的公开说明，不推断额外能力。 */
    public static final String CAPABILITY = "【%s】的公开能力说明如下。\n%s\n公开说明未列出的功能或文件格式，我无法确认。";

    /** 附件缺失、读取失败或没有有效识别结果。 */
    public static final String INVALID_ATTACHMENT = "附件不可用或未能识别，请检查文件后重新发送。";

    /** 原始请求与相同请求 ID 的历史内容不匹配。 */
    public static final String REQUEST_CONFLICT = "同一请求 ID 不能用于不同消息。";

    /** 原轮次需要主控但当前配置不允许重试。 */
    public static final String RETRY_TARGET_UNAVAILABLE = "主智能体已关闭，无法原位重试。请指定智能体后作为新消息发送。";

    /** 常量类不允许实例化。 */
    private IntakeMessages() {}
}
