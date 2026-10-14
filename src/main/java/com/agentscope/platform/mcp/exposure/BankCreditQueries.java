package com.agentscope.platform.mcp.exposure;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** BankCreditQueries 类型，封装当前模块的数据与行为。 */
public interface BankCreditQueries {

    /** 处理 screen 对应的业务逻辑。 */
    Map<String, Object> screen(String bankCode, List<String> customerCodes, LocalDate asOfDate);
}
