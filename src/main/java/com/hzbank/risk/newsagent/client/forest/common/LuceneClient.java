package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.*;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.*;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface LuceneClient {

    /**
     * 模糊匹配操作员信息
     *
     * @param keyword 操作员信息关键字
     * @param nodeNo  限定机构，只在当前机构的所有子机构和本机构范围内查询
     * @return 返回
     */
    @Get(url = "lucene/searchOper", dataType = "json")
    ForestResponse<ResultObject<List<OperBaseInfoDTO>>> searchOper(@Query("keyword") String keyword,
                                                                   @Query("nodeNo") String nodeNo);

    /**
     * 模糊匹配客户信息
     *
     * @param keyword  客户信息关键字
     * @param custType 默认不传匹配全部客户，也可限定客户类型（00-对私，01-对公）
     * @return 返回
     */
    @Get(url = "lucene/searchCust", dataType = "json")
    ForestResponse<ResultObject<List<CustSearchDTO>>> searchCust(@Query(value = "keyword") String keyword,
                                                                 @Query(value = "custType") String custType);

    /**
     * 模糊匹配机构信息
     *
     * @param orgnzationTreeDto 机构查询参数
     * @return 返回
     */
    @Post(url = "/lucene/searchNode", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<List<NodeSearchDTO>>> searchNode(@Body OrgnzationTreeDTO orgnzationTreeDto);

    /**
     * 模糊匹配应用岗位信息
     *
     * @param keyword 应用岗位信息关键字
     * @return 返回
     */
    @Get(url = "lucene/searchPost", dataType = "json")
    ForestResponse<ResultObject<List<AppPosDTO>>> searchPost(@Query("keyword") String keyword);

    /**
     * 模糊匹配产品信息
     *
     * @param keyword 产品信息关键字
     * @return 返回
     */
    @Get(url = "lucene/searchProduct", dataType = "json")
    ForestResponse<ResultObject<List<ProductSearchDTO>>> searchProduct(@Query("keyword") String keyword);

    /**
     * 模糊匹配核算网点信息
     *
     * @param keyword 核算网点信息关键字
     * @return 返回
     */
    @Get(url = "lucene/searchNodeArea", dataType = "json")
    ForestResponse<ResultObject<List<NodeAreaDTO>>> searchNodeArea(@Query("keyword") String keyword);

    /**
     * 模糊匹配授信投资产品信息
     *
     * @param keyword 授信投资产品信息关键字
     * @return 返回
     */
    @Get(url = "lucene/searchCreditProduct", dataType = "json")
    ForestResponse<ResultObject<List<BsgIcrtCustomerRegDTO>>> searchCreditProduct(@Query("keyword") String keyword);

    /**
     * 模糊匹配集团信息
     *
     * @param keyword       关键字
     * @param custCycleType 集团与关联类型 1：集团，2：关联圈
     * @return 返回
     */
    @Get(url = "lucene/searchGroup", dataType = "json")
    ForestResponse<ResultObject<List<BsgGrcGroupDTO>>> searchGroup(@Query(value = "keyword") String keyword,
                                                                   @Query(value = "custCycleType") String custCycleType);

    /**
     * 模糊匹配菜单信息
     *
     * @param keyword 菜单匹配信息
     * @param operNo  操作员号
     * @param appName 服务名
     * @return 返回
     */
    @Get(url = "lucene/searchMenu", dataType = "json")
    ForestResponse<ResultObject<List<AuthSysMenuInfoDTO>>> searchMenu(@Query(value = "keyword") String keyword,
                                                                      @Query(value = "operNo") String operNo,
                                                                      @Query(value = "appName") String appName);

}
