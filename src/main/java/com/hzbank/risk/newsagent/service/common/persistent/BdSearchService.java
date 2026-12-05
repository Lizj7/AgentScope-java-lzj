package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;

/**
 * 百度千帆AI智能搜索服务
 *
 * @author cbow
 */
@SuppressWarnings("unused")
public interface BdSearchService {

    /**
     * 通过 query 全网召回相关网页
     *
     * @param requestBody 请求参数（含准入约定字段与业务参数params）
     * @return 产品报文
     */
    BdSearchReturnObject search(BdSearchRequestBody requestBody);

}
