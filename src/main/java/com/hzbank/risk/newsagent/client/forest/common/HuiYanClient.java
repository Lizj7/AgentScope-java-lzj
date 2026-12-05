package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Header;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.huiyan.HuiYanResponse;

/**
 * 慧眼（finchinaPC）客户端
 * <p>
 * GET {baseURL}/xinsight2/finchinaPC/getData.action?root_type=securities，
 * 需在 header 中传 dataId 才能获取到数据。
 *
 * @author cbow
 */
@BaseRequest(baseURL = "${huiyan.url}")
public interface HuiYanClient {

    /**
     * 查询热门消息数据
     *
     * @param dataId   header 中的 dataId（可配置，测试环境为 953）
     * @param rootType 固定查询参数 root_type，如 securities
     * @return 返回
     */
    @Get(url = "/xinsight2/finchinaPC/getData.action", dataType = "json")
    ForestResponse<HuiYanResponse> getData(@Header("dataId") String dataId,
                                           @Query("root_type") String rootType);

}
