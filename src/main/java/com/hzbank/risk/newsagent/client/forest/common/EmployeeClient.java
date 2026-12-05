package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface EmployeeClient {

    /**
     * 根据员工号查询员工信息
     *
     * @param emplNo 员工号
     * @return 返回
     */
    @Get(url = "/empl/findEmplByEmplNo", dataType = "json")
    ForestResponse<ResultObject<BsgSsoEmplDTO>> findEmplByEmplNo(@Query("emplNo") String emplNo);

    /**
     * 根据操作员号查询员工信息
     *
     * @param operNo 操作员号
     * @return 返回
     */
    @Get(url = "/empl/findEmplByOperNo", dataType = "json")
    ForestResponse<ResultObject<BsgSsoEmplDTO>> findEmplByOperNo(@Query("operNo") String operNo);

}
