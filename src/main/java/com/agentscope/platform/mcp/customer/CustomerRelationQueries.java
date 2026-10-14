package com.agentscope.platform.mcp.customer;

import java.util.List;
import java.util.Map;

/** CustomerRelationQueries 类型，封装当前模块的数据与行为。 */
public interface CustomerRelationQueries {

    /** 处理 searchCustomers 对应的业务逻辑。 */
    Map<String, Object> searchCustomers(String keyword, int limit);

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getRelatedCompanies(
            String customer, int maxDepth, List<String> relationTypes);

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getRelationPath(String sourceCustomer, String targetCustomer, int maxDepth);
}
