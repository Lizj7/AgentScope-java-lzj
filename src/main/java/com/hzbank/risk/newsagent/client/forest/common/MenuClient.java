package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;

import java.util.Map;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface MenuClient {

    /**
     * 根据操作员编号和app名称获取vue菜单树
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @Get(url = "/sys/menu/findByAppNoAndRoles", dataType = "json")
    ForestResponse<ResultObject<AuthSysMenuInfoDTO>> findByAppNoAndRoles(@Query("operNo") String operNo,
                                                                         @Query("appName") String appName);

    /**
     * 根据操作员编号和app名称获取按钮权限
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @Get(url = "/sys/menu/findButtonsByRolesV3", dataType = "json")
    ForestResponse<ResultObject<Map<String, AuthSysMenuInfoDTO>>> findButtonsByRoles(@Query("operNo") String operNo,
                                                                                     @Query("appName") String appName);

}
