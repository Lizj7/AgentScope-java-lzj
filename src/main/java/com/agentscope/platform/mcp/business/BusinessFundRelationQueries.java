package com.agentscope.platform.mcp.business;

import java.util.List;
import java.util.Map;

/** BusinessFundRelationQueries 类型，封装当前模块的数据与行为。 */
public interface BusinessFundRelationQueries {

    /** 处理 searchBusinessEntities 对应的业务逻辑。 */
    Map<String, Object> searchBusinessEntities(String keyword, int limit);

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getBusinessPartners(
            String customer, String role, List<String> relationTypes);

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getFundFlows(String customer, String direction, List<String> relationTypes);

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getBusinessRelationPath(
            String sourceCustomer, String targetCustomer, int maxDepth);
}
