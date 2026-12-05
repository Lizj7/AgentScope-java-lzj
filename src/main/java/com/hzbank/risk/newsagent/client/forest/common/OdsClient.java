package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface OdsClient {

    /**
     * 汇聚平台-被动分发
     *
     * @param requestInfoBodyDto 被动分发参数
     * @return 返回
     */
    @Post(url = "/ods/handOut", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<OdsOutputDTO>> handOut(@Body RequestInfoBodyDTO requestInfoBodyDto);

}
