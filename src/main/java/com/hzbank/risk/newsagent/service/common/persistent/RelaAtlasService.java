package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;

/**
 * 关联图谱查询服务
 *
 * @author cbow
 */
@SuppressWarnings("unused")
public interface RelaAtlasService {

    /**
     * 关联图谱查询
     * <p>
     * 当传入中心客户客户号，查询层级以及关联类型时，返回所有中心客户相关联的关联企业及个人数据。
     *
     * @param request 请求参数（objId 必传）
     * @return 节点与边数据
     */
    RelaAtlasReturnObject queryRelaData(RelaAtlasQueryRequest request);

}
