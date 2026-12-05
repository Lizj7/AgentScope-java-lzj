package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;

import java.util.List;

/**
 * 客户舆情排查宽表查询服务
 *
 * @author cbow
 */
public interface RiskProfileSnapshotService {

    /**
     * 按行业检索词对 industry_agg 字段模糊匹配，返回去重后的客户号与客户名称
     *
     * @param keyword 行业检索词
     * @return 客户列表
     */
    List<RiskProfileCustomerItem> searchByIndustryKeyword(String keyword);

    /**
     * 按客户号查询该客户信息
     *
     * @param custNo 行内客户号
     * @return 客户信息列表
     */
    List<RiskProfileCustInfo> queryCustInfoByCustNo(String custNo);
}
