package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Body;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustRelaQueryOutputDetailDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustomerQueryDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.UpdateDto;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface CustManageClient {

    /**
     * 客户主办信息查询
     *
     * @param customerQueryDetailList 客户主办查询对象
     * @return 返回
     */
    @Post(url = "/ctmn/custManage/custRela/custRelaQuery", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<CustRelaQueryOutputDetailDTO>> custRelaQuery(@Body List<CustomerQueryDetail> customerQueryDetailList);

    /**
     * 客户经营性主办查询
     *
     * @param customerQueryDetailList 客户经营性主办查询对象
     * @return 返回
     */
    @Post(url = "/ctmn/custManage/custRela/custSaleQuery", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<CustRelaQueryOutputDetailDTO>> custSaleQuery(@Body List<CustomerQueryDetail> customerQueryDetailList);

    /**
     * 经营性主办调整，根据客户号（单笔/多笔）及其他信息，更新经营性主办关系
     * <p>
     * UpdateDto--具体看文档说明
     * <p>
     * updateType--1--新增
     * updateType--2--变更
     * updateType--3--新增/变更
     * updateType--4--失效
     * updateType--5--释放至机构
     * updateType--6--客户经理机构变更
     *
     * @param updateDtoList 经营性主办分配集合
     * @param updateType    变更场景
     * @return 返回
     */
    @Post(url = "/ctmn/custManage/custSale/custSaleAjust", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<Boolean>> custSaleAjust(@Body List<UpdateDto> updateDtoList, @Query("updateType") String updateType);

}
