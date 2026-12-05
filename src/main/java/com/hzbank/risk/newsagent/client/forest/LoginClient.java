package com.hzbank.risk.newsagent.client.forest;

import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Header;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.annotation.Var;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.common.JSONResponse;
import com.hzbank.risk.newsagent.dto.tripartite.login.HeagleRequestBody;

import java.util.Map;

/**
 * @Author liumin
 */
public interface LoginClient {

    /**
     * 获取sessionId
     *
     * @param url               请求路径
     * @param header            请求头参数
     * @param heagleRequestBody 请求参数
     * @return 返回
     */
    @Post(url = "${url}", contentType = "application/json", dataType = "json")
    ForestResponse<JSONResponse<Map<String, String>>> getSessionId(@Var("url") String url,
                                                                   @Header Map<String, String> header,
                                                                   @Body HeagleRequestBody heagleRequestBody);

}
