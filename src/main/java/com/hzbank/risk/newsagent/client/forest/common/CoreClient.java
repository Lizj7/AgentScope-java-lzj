package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;

import java.math.BigDecimal;
import java.util.LinkedHashMap;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface CoreClient {

    /**
     * 根据币种和交易日期查询最新汇率
     *
     * @param curType 币种
     * @param date    交易日期（yyyy-MM-dd）
     * @return 返回
     */
    @Get(value = "/core/queryExchgQry", dataType = "json")
    ForestResponse<ResultObject<BigDecimal>> queryExchgQry(@Query("curType") String curType, @Query("date") String date);

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日每天情况
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @Get(value = "/core/queryHolidayMap", dataType = "json")
    ForestResponse<ResultObject<LinkedHashMap<String, String>>> queryHolidayMap(@Query("startDt") String startDt,
                                                                                @Query("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日统计天数
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @Get(value = "/core/queryHolidayCount", dataType = "json")
    ForestResponse<ResultObject<Integer>> queryHolidayCount(@Query("startDt") String startDt,
                                                            @Query("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @Get(value = "/core/queryWorkdayMap", dataType = "json")
    ForestResponse<ResultObject<LinkedHashMap<String, String>>> queryWorkdayMap(@Query("startDt") String startDt,
                                                                                @Query("endDt") String endDt);

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日统计天数
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    @Get(value = "/core/queryWorkdayCount", dataType = "json")
    ForestResponse<ResultObject<Integer>> queryWorkdayCount(@Query("startDt") String startDt,
                                                            @Query("endDt") String endDt);

}
