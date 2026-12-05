package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.micro.risk.auth.dto.RoleInfoDTO;
import com.hzbank.risk.newsagent.util.ResultObject;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface RoleClient {

    /**
     * 根据操作员编号和app名称获取角色
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @Get(url = "/role/findRoleEnames", dataType = "json")
    ForestResponse<ResultObject<List<String>>> findRoleEnames(@Query("operNo") String operNo,
                                                              @Query("appName") String appName);

    /**
     * 查找该用户拥有的角色
     *
     * @param operNo  操作员
     * @param appName 服务名
     * @return 返回
     */
    @Get(url = "/role/findRoleListByOperNo", dataType = "json")
    ForestResponse<ResultObject<List<RoleInfoDTO>>> findRoleListByOperNo(@Query("operNo") String operNo,
                                                                         @Query("appName") String appName);

}
