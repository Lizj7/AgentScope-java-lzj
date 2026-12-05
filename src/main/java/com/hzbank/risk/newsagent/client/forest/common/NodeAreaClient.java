package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface NodeAreaClient {

    /**
     * 根据网点编号获取核算网点
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @Get(url = "/nodeArea/findNodeByAreaCode", dataType = "json")
    ForestResponse<ResultObject<NodeAreaDTO>> findNodeByAreaCode(@Query("areaCode") String areaCode);

    /**
     * 根据网点编号获取网点名称
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @Get(url = "/nodeArea/findAreaNameByCode", dataType = "json")
    ForestResponse<ResultObject<String>> findAreaNameByCode(@Query("areaCode") String areaCode);

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @Get(url = "/nodeAreaRela/findNodesByAreaCode", dataType = "json")
    ForestResponse<ResultObject<List<NodeBaseInfoDTO>>> findNodesByAreaCode(@Query("areaCode") String areaCode);

}
