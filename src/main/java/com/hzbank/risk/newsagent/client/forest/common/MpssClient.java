package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface MpssClient {

    /**
     * 创建消息服务
     *
     * @param msgInfoInputDetailList 消息实体信息
     * @return 返回
     */
    @Post(url = "/crm/createMsg", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<HeagleOutput>> createMsg(@Body List<MsgInfoInputDetail> msgInfoInputDetailList);

}
