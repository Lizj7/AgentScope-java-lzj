package com.hzbank.risk.newsagent.service.screening;

import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;

/** 行内关联图谱查询适配器，隔离本地兜底开关与远端图谱服务调用。 */
public interface RelationAtlasAdapter {

    /**
     * 按中心客户号查询关联图谱节点与边数据。
     *
     * @param custNo 中心客户行内客户号
     * @return 图谱返回结果（空图谱时 nodes/edges 为空列表）
     */
    RelaAtlasReturnObject queryRelaData(String custNo);
}
