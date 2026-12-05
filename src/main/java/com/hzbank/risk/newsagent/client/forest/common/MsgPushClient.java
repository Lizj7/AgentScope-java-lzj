package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.MsgPushRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.MsgPushResponse;

/**
 * 消息推送客户端（MPSS MESS0001）
 * <p>
 * 接口地址：/mpss/mpev/MESS0001/v1.0.0，交易码 MES50001。
 *
 * @author cbow
 */
@BaseRequest(baseURL = "${mpss.url}")
public interface MsgPushClient {

    /**
     * 消息推送
     *
     * @param requestBody 请求参数
     * @return 返回
     */
    @Post(url = "/mpss/mpev/MESS0001/v1.0.0", contentType = "application/json", dataType = "json")
    ForestResponse<MsgPushResponse> pushMessage(@Body MsgPushRequestBody requestBody);

}
