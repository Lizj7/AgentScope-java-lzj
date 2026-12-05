package com.hzbank.risk.newsagent.common.platform.constant;

/** ValidationLimits 的默认参数与边界值。 */
public final class ValidationLimits {

    /** 创建业务对象并返回处理结果。 */
    private ValidationLimits() {}

    /** max name length。 */
    public static final int MAX_NAME_LENGTH = 128;

    /** max display name length。 */
    public static final int MAX_DISPLAY_NAME_LENGTH = 160;

    /** max description length。 */
    public static final int MAX_DESCRIPTION_LENGTH = 2000;

    /** max resource path length。 */
    public static final int MAX_RESOURCE_PATH_LENGTH = 500;

    /** max media type length。 */
    public static final int MAX_MEDIA_TYPE_LENGTH = 120;

    /** max change note length。 */
    public static final int MAX_CHANGE_NOTE_LENGTH = 500;

    /** max command length。 */
    public static final int MAX_COMMAND_LENGTH = 500;

    /** max url length。 */
    public static final int MAX_URL_LENGTH = 1000;

    /** uuid length。 */
    public static final int UUID_LENGTH = 36;

    /** max agent input length。 */
    public static final int MAX_AGENT_INPUT_LENGTH = 100000;

    /** max short description length。 */
    public static final int MAX_SHORT_DESCRIPTION_LENGTH = 500;

    /** max review comment length。 */
    public static final int MAX_REVIEW_COMMENT_LENGTH = 2000;

    /** max search keyword length。 */
    public static final int MAX_SEARCH_KEYWORD_LENGTH = 100;

    /** max customer codes。 */
    public static final int MAX_CUSTOMER_CODES = 500;

    /** max customer code length。 */
    public static final int MAX_CUSTOMER_CODE_LENGTH = 64;
}
