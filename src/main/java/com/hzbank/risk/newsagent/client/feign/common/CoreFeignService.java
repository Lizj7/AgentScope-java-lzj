package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.CoreFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.math.BigDecimal;
import java.util.LinkedHashMap;

/**
 * @author yf014
 */
@FeignClient(contextId = "coreFeignService", value = "micro-risk-auth-check", fallbackFactory = CoreFeignServiceImpl.class)
public interface CoreFeignService {

    /**
     * 根据外币币种和交易日期查询最新人名币汇率
     *
     * @param curType 币种，仅支持行内两位编码的汇率编码
     * @param date    交易日期（yyyy-MM-dd）
     * @return 返回
     */
    @GetMapping("/core/queryExchgQry")
    @ResponseBody
    ResultObject<BigDecimal> queryExchgQry(@RequestParam("curType") String curType, @RequestParam("date") String date);

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日每天情况
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @GetMapping("/core/queryHolidayMap")
    @ResponseBody
    ResultObject<LinkedHashMap<String, String>> queryHolidayMap(@RequestParam("startDt") String startDt,
                                                                @RequestParam("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日统计天数
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @GetMapping("/core/queryHolidayCount")
    @ResponseBody
    ResultObject<Integer> queryHolidayCount(@RequestParam("startDt") String startDt,
                                            @RequestParam("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @GetMapping("/core/queryWorkdayMap")
    @ResponseBody
    ResultObject<LinkedHashMap<String, String>> queryWorkdayMap(@RequestParam("startDt") String startDt,
                                                                @RequestParam("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日统计天数
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @GetMapping("/core/queryWorkdayCount")
    @ResponseBody
    ResultObject<Integer> queryWorkdayCount(@RequestParam("startDt") String startDt,
                                            @RequestParam("endDt") String endDt);

}
