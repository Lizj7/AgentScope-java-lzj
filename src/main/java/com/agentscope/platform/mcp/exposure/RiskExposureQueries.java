package com.agentscope.platform.mcp.exposure;

import java.util.List;
import java.util.Map;

/** RiskExposureQueries 类型，封装当前模块的数据与行为。 */
public interface RiskExposureQueries {

    /** 读取当前对象的配置或业务属性。 */
    Map<String, Object> getCustomerExposures(
            String customer, String role, List<String> exposureTypes);

    /** 处理 aggregateRiskExposure 对应的业务逻辑。 */
    Map<String, Object> aggregateRiskExposure(List<String> customers);
}
