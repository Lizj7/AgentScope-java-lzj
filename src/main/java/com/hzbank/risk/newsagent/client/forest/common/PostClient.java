package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface PostClient {

    /**
     * 根据应用岗位编码获取应用岗位名称
     *
     * @param appPosCode 应用岗位编码
     * @return 返回
     */
    @Get(url = "/posmenu/findPosNameByAppCode", dataType = "json")
    ForestResponse<ResultObject<String>> findPosNameByAppCode(@Query("appPosCode") String appPosCode);

    /**
     * 根据基础岗位编码获取基础岗位名称
     *
     * @param basePosCode 基础岗位编码
     * @return 返回
     */
    @Get(url = "/posmenu/findPosNameByBaseCode", dataType = "json")
    ForestResponse<ResultObject<String>> findPosNameByBaseCode(@Query("basePosCode") String basePosCode);

}
