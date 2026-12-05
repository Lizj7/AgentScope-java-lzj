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
public interface NodeAreaRelaClient {

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @Get(url = "/nodeAreaRela/findNodesByAreaCode", dataType = "json")
    ForestResponse<ResultObject<List<NodeBaseInfoDTO>>> findNodesByAreaCode(@Query("areaCode") String areaCode);

    /**
     * 根据机构号查询网点信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Get(url = "/nodeAreaRela/findAreaByNodeNo", dataType = "json")
    ForestResponse<ResultObject<NodeAreaDTO>> findNodeAreaByNodeNo(@Query("nodeNo") String nodeNo);

}
