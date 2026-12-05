package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.CustManageFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustRelaQueryOutputDetailDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustomerQueryDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.UpdateDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "custManageFeignService", value = "micro-risk-auth-check", fallbackFactory = CustManageFeignServiceImpl.class)
public interface CustManageFeignService {

    /**
     * 客户主办信息查询
     *
     * @param customerQueryDetailList 客户主办查询对象
     * @return 返回
     */
    @PostMapping("/ctmn/custManage/custRela/custRelaQuery")
    @ResponseBody
    ResultObject<CustRelaQueryOutputDetailDTO> custRelaQuery(@RequestBody List<CustomerQueryDetail> customerQueryDetailList);

    /**
     * 客户经营性主办查询
     *
     * @param customerQueryDetailList 客户经营性主办查询对象
     * @return 返回
     */
    @PostMapping("/ctmn/custManage/custRela/custSaleQuery")
    @ResponseBody
    ResultObject<CustRelaQueryOutputDetailDTO> custSaleQuery(@RequestBody List<CustomerQueryDetail> customerQueryDetailList);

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
    @PostMapping("/ctmn/custManage/custSale/custSaleAjust")
    @ResponseBody
    ResultObject<Boolean> custSaleAjust(@RequestBody List<UpdateDto> updateDtoList, @RequestParam("updateType") String updateType);

}
