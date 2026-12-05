package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasResponse;

/**
 * 关联图谱查询客户端
 * <p>
 * 接口地址：
 * 测试：http://www.risksit.hzbtest:8080/riskRelaAtlas/risk/relaAtlas/queryRelaData
 * 生产：http://www.risk.hzb:8080/riskRelaAtlas/risk/relaAtlas/queryRelaData
 * <p>
 * 当传入中心客户客户号，查询层级以及关联类型时，返回所有中心客户相关联的关联企业及个人数据。
 *
 * @author cbow
 */
@BaseRequest(baseURL = "${rela.atlas.url}")
public interface RelaAtlasClient {

    /**
     * 关联图谱查询
     *
     * @param requestBody 请求参数
     * @return 返回
     */
    @Post(url = "/risk/relaAtlas/queryRelaData", contentType = "application/json", dataType = "json")
    ForestResponse<RelaAtlasResponse> queryRelaData(@Body RelaAtlasQueryRequest requestBody);

}
