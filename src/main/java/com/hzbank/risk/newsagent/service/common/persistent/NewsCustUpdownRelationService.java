package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;

import java.util.List;

/**
 * 客户上下游关系查询服务
 * <p>
 * 数据源：bsg_news_cust_updown_relation 表。
 *
 * @author cbow
 */
public interface NewsCustUpdownRelationService {

    /**
     * 按客户号列表批量查询上下游关系记录，返回完整业务字段（含中文描述）。
     *
     * @param custNos 行内客户号列表（至少一个非空元素）
     * @return 匹配到的全部记录；无匹配时返回空集合
     */
    List<NewsCustUpdownRelationItem> queryByCustNos(List<String> custNos);
}
