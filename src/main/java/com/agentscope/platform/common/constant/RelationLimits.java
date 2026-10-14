package com.agentscope.platform.common.constant;

/** RelationLimits 的默认参数与边界值。 */
public final class RelationLimits {

    /** 创建业务对象并返回处理结果。 */
    private RelationLimits() {}

    /** default search limit。 */
    public static final int DEFAULT_SEARCH_LIMIT = 20;

    /** default search depth。 */
    public static final int DEFAULT_SEARCH_DEPTH = 3;

    /** max depth。 */
    public static final int MAX_DEPTH = 50;

    /** max results。 */
    public static final int MAX_RESULTS = 100;

    /** default max depth。 */
    public static final int DEFAULT_MAX_DEPTH = 4;

    /** path upper bound。 */
    public static final int PATH_UPPER_BOUND = 99;
}
