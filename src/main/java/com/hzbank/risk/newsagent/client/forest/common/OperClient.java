package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.*;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoOperatorDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodePostDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface OperClient {

    /**
     * 根据操作员编号获取操作员基本信息
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    @Get(url = "/oper/findOperByOperNo", dataType = "json")
    ForestResponse<ResultObject<OperBaseInfoDTO>> findOperByOperNo(@Query("operNo") String operNo);

    /**
     * 根据操作员号集合查询操作员信息
     *
     * @param operNos 操作员号集合
     * @return 返回
     */
    @Get(url = "/oper/findOperByOperNos", dataType = "json")
    ForestResponse<ResultObject<List<OperBaseInfoDTO>>> findOperByOperNos(@Body List<String> operNos);

    /**
     * 根据操作员编号得到操作员名称
     *
     * @param operNo 操作员编号
     * @return 返回 返回
     */
    @Get(url = "/oper/findOperNameByOperNo", dataType = "json")
    ForestResponse<ResultObject<String>> findOperNameByOperNo(@Query("operNo") String operNo);

    /**
     * 查询操作员应用岗位
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    @Get(url = "/oper/findAppPosCodeByOperNo", dataType = "json")
    ForestResponse<ResultObject<List<String>>> findAppPosCodeByOperNo(@Query("operNo") String operNo);

    /**
     * 当appPosCode不为空，nodeNo为空，根据应用岗位查询操作员编号集合
     * 当appPosCode为空，nodeNo不为空，根据机构号查询操作员编号集合
     * 当appPosCode和nodeNo都不为空，根据应用岗位和机构号查询操作员编号集合
     * 当appPosCode和nodeNo都为空则返回空
     *
     * @param appPosCode 应用岗位
     * @param nodeNo     机构号
     * @return 返回
     */
    @Get(url = "/oper/findOperatorNoByAppPosCode", dataType = "json")
    ForestResponse<ResultObject<List<String>>> findOperatorNoByAppPosCode(@Query("appPosCode") String appPosCode,
                                                                          @Query("nodeNo") String nodeNo);

    /**
     * 根据机构号查询机构下所有操作员
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Get(url = "/oper/findOperByNodeNo", dataType = "json")
    ForestResponse<ResultObject<List<OperBaseInfoDTO>>> findOperByNodeNo(@Query("nodeNo") String nodeNo);

    /**
     * 根据机构号集合和基础岗位集合查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodePostDto 机构号岗位参数
     * @return 返回
     */
    @Post(url = "/oper/findOperatorsByNodeNoAndBasePos", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<List<BsgSsoOperatorDTO>>> findOperatorsByNodeNoAndBasePos(@Body NodePostDTO nodePostDto);

    /**
     * 根据机构号集合和应用岗位集合查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodePostDto 机构号岗位参数
     * @return 返回
     */
    @Post(url = "/oper/findOperatorsByNodeNoAndAppPos", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<List<BsgSsoOperatorDTO>>> findOperatorsByNodeNoAndAppPos(@Body NodePostDTO nodePostDto);

}
