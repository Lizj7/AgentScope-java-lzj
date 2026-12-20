package com.hzbank.risk.newsagent.service.screening;

import java.util.Optional;

/** 客户号模糊查号适配器，统一屏蔽行内 Lucene 与本地宽表降级实现差异。 */
public interface CustomerLookupAdapter {

    /** 客户查号命中的最优记录。 */
    record LookupResult(String custNo, String custName) {}

    /**
     * 按企业名称关键字查找匹配度最高的行内客户号。
     *
     * @param keyword 企业名称或关键字
     * @return 最优匹配客户；无匹配时返回空
     */
    Optional<LookupResult> lookupByName(String keyword);
}
