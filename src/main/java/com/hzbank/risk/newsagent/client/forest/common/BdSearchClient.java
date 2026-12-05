package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchResponse;

/**
 * 百度千帆AI智能搜索客户端
 * <p>
 * 产品编号：publicBdSearch，通过 query 全网召回相关网页。
 *
 * @author cbow
 */
@BaseRequest(baseURL = "${baidu.search.url}")
public interface BdSearchClient {

    /**
     * 百度千帆AI智能搜索
     *
     * @param requestBody 请求参数
     * @return 返回
     */
    @Post(url = "/externalDispatch/dispatchApi", contentType = "application/json", dataType = "json")
    ForestResponse<BdSearchResponse> search(@Body BdSearchRequestBody requestBody);

}
