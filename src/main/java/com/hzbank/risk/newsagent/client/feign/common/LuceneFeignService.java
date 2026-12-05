package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.LuceneFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "luceneFeignService", value = "micro-risk-auth-check", fallbackFactory = LuceneFeignServiceImpl.class)
public interface LuceneFeignService {

    /**
     * 模糊匹配操作员信息
     *
     * @param keyword 操作员信息关键字
     * @param nodeNo  限定机构，只在当前机构的所有子机构和本机构范围内查询
     * @return 返回
     */
    @GetMapping("/lucene/searchOper")
    @ResponseBody
    ResultObject<List<OperBaseInfoDTO>> searchOper(@RequestParam("keyword") String keyword,
                                                   @RequestParam("nodeNo") String nodeNo);

    /**
     * 模糊匹配客户信息
     *
     * @param keyword  客户信息关键字
     * @param custType 默认不传匹配全部客户，也可限定客户类型（00-对私，01-对公）
     * @return 返回
     */
    @GetMapping("/lucene/searchCust")
    @ResponseBody
    ResultObject<List<CustSearchDTO>> searchCust(@RequestParam(value = "keyword") String keyword,
                                                 @RequestParam(value = "custType") String custType);

    /**
     * 模糊匹配机构信息
     *
     * @param orgnzationTreeDto 机构查询参数
     * @return 返回
     */
    @PostMapping("/lucene/searchNode")
    @ResponseBody
    ResultObject<List<NodeSearchDTO>> searchNode(@RequestBody OrgnzationTreeDTO orgnzationTreeDto);

    /**
     * 模糊匹配应用岗位信息
     *
     * @param keyword 应用岗位信息关键字
     * @return 返回
     */
    @GetMapping("/lucene/searchPost")
    @ResponseBody
    ResultObject<List<AppPosDTO>> searchPost(@RequestParam("keyword") String keyword);

    /**
     * 模糊匹配产品信息
     *
     * @param keyword 产品信息关键字
     * @return 返回
     */
    @GetMapping("/lucene/searchProduct")
    @ResponseBody
    ResultObject<List<ProductSearchDTO>> searchProduct(@RequestParam("keyword") String keyword);

    /**
     * 模糊匹配核算网点信息
     *
     * @param keyword 核算网点信息关键字
     * @return 返回
     */
    @GetMapping("/lucene/searchNodeArea")
    @ResponseBody
    ResultObject<List<NodeAreaDTO>> searchNodeArea(@RequestParam("keyword") String keyword);

    /**
     * 模糊匹配授信投资产品信息
     *
     * @param keyword 授信投资产品信息关键字
     * @return 返回
     */
    @GetMapping("/lucene/searchCreditProduct")
    @ResponseBody
    ResultObject<List<BsgIcrtCustomerRegDTO>> searchCreditProduct(@RequestParam("keyword") String keyword);

    /**
     * 模糊匹配集团信息
     *
     * @param keyword       关键字
     * @param custCycleType 集团与关联类型 1：集团，2：关联圈
     * @return 返回
     */
    @GetMapping("/lucene/searchGroup")
    @ResponseBody
    ResultObject<List<BsgGrcGroupDTO>> searchGroup(@RequestParam(value = "keyword") String keyword,
                                                   @RequestParam(value = "custCycleType") String custCycleType);

    /**
     * 模糊匹配菜单信息
     *
     * @param keyword 菜单匹配信息
     * @param operNo  操作员号
     * @param appName 服务名
     * @return 返回
     */
    @GetMapping("/lucene/searchMenu")
    @ResponseBody
    ResultObject<List<AuthSysMenuInfoDTO>> searchMenu(@RequestParam(value = "keyword") String keyword,
                                                      @RequestParam(value = "operNo") String operNo,
                                                      @RequestParam(value = "appName") String appName);

}
