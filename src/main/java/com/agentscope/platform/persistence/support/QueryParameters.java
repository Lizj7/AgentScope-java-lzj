package com.agentscope.platform.persistence.support;

import java.util.LinkedHashMap;

/** XML 命名参数容器；支持可空值，仅用于输入绑定，不用于读取查询结果。 */
public final class QueryParameters extends LinkedHashMap<String, Object> {

    /** 创建空参数集合。 */
    public QueryParameters() {
        super();
    }

    /** 从已有命名参数创建集合。 */
    public QueryParameters(java.util.Map<String, ?> values) {
        putAll(values);
    }

    /** 创建带一个命名参数的集合。 */
    public QueryParameters(String name, Object value) {
        addValue(name, value);
    }

    /** 添加预编译绑定参数，保留 null 的数据库语义。 */
    public QueryParameters addValue(String name, Object value) {
        put(name, value);
        return this;
    }
}
