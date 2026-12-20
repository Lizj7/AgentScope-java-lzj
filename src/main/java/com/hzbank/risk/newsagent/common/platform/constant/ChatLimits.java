package com.hzbank.risk.newsagent.common.platform.constant;

/** ChatLimits 的默认参数与边界值。 */
public final class ChatLimits {

    /** 创建业务对象并返回处理结果。 */
    private ChatLimits() {}

    /** max message characters。 */
    public static final int MAX_MESSAGE_CHARACTERS = 12000;

    /** default temperature。 */
    public static final double DEFAULT_TEMPERATURE = 0.5;

    /** model stream timeout seconds。 */
    public static final int MODEL_STREAM_TIMEOUT_SECONDS = 90;

    /** model completion timeout seconds。 */
    public static final int MODEL_COMPLETION_TIMEOUT_SECONDS = 100;

    /** http async timeout millis。 */
    public static final int HTTP_ASYNC_TIMEOUT_MILLIS = 210000;

    /** partial save interval millis。 */
    public static final int PARTIAL_SAVE_INTERVAL_MILLIS = 750;

    /** reply wait seconds。 */
    public static final int REPLY_WAIT_SECONDS = 180;

    /** max history characters。 */
    public static final int MAX_HISTORY_CHARACTERS = 16000;

    /** 自由模式智能体直连拼接同智能体历史时的最大字符预算。 */
    public static final int FREE_AGENT_MAX_HISTORY_CHARACTERS = 3000;

    /** max title length。 */
    public static final int MAX_TITLE_LENGTH = 120;

    /** active request expiry minutes。 */
    public static final int ACTIVE_REQUEST_EXPIRY_MINUTES = 5;
}
