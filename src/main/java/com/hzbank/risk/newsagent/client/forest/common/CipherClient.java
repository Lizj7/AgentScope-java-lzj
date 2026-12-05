package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;

/**
 * @author yf014
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface CipherClient {

    /**
     * mac计算
     *
     * @param macDto 输入参数
     * @return 返回
     */
    @Post(url = "/cipher/generateMac", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<String>> generateMac(@Body MacDTO macDto);

    /**
     * mac校验
     *
     * @param macDto 输入参数
     * @return 返回
     */
    @Post(url = "/cipher/verifyMac", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<Boolean>> verifyMac(@Body MacDTO macDto);

}
