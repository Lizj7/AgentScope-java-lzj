package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.FlyWolfOperDTO;

import java.util.List;

/**
 * @author yf014
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface FlyWolfClient {

    /**
     * 飞狼发送消息通知给个人接口
     *
     * @param receiveIds 要发送的个人的飞狼id，（多人使用“,”隔开）
     * @param content    发送内容（不能超过750个字）
     * @return 返回
     */
    @Get(url = "/flyWolf/sendMessage", dataType = "json")
    ForestResponse<ResultObject<String>> sendMessage(@Query("receiveIds") String receiveIds,
                                                     @Query("content") String content);

    /**
     * 通过姓名/用户名模糊搜索查询飞狼人员信息
     *
     * @param operName 要查询的人员姓名
     * @return 返回
     */
    @Get(url = "/flyWolf/getByOperName", dataType = "json")
    ForestResponse<ResultObject<List<FlyWolfOperDTO>>> getByOperName(@Query("operName") String operName);

}
