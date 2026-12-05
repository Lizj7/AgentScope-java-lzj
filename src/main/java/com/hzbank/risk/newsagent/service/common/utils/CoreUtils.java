package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.CoreService;

import java.math.BigDecimal;
import java.util.Date;
import java.util.LinkedHashMap;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CoreUtils {

    private static CoreService coreService;

    private CoreUtils() {
    }

    public static void setCoreService(CoreService coreService) {
        CoreUtils.coreService = coreService;
    }

    /**
     * 根据外币币种和交易日期查询最新人名币汇率
     *
     * @param curType 币种，仅支持行内两位编码的汇率编码
     * @param date    交易日期（yyyy-MM-dd）
     * @return 返回
     */
    public static BigDecimal queryExchgQry(String curType, String date) {
        return coreService.queryExchgQry(curType, date);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日每天情况
     *
     * @param startDt 开始日期
     * @param endDt   结束日期 前闭后闭
     * @return 返回
     */
    public static LinkedHashMap<String, String> queryHolidayMap(String startDt, String endDt) {
        return coreService.queryHolidayMap(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日每天情况
     *
     * @param startDt 开始日期
     * @param endDt   结束日期 前闭后闭
     * @return 返回
     */
    public static LinkedHashMap<String, String> queryHolidayMap(Date startDt, Date endDt) {
        return coreService.queryHolidayMap(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日统计天数
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    public static Integer queryHolidayCount(String startDt, String endDt) {
        return coreService.queryHolidayCount(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的节假日统计天数
     *
     * @param startDt 开始日期
     * @param endDt   结束日期
     * @return 返回
     */
    public static Integer queryHolidayCount(Date startDt, Date endDt) {
        return coreService.queryHolidayCount(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期
     * @param endDt   结束日期 前闭后闭
     * @return 返回
     */
    public static LinkedHashMap<String, String> queryWorkdayMap(String startDt, String endDt) {
        return coreService.queryWorkdayMap(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期
     * @param endDt   结束日期
     * @return 返回
     */
    public static LinkedHashMap<String, String> queryWorkdayMap(Date startDt, Date endDt) {
        return coreService.queryWorkdayMap(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期（yyyy-MM-dd）
     * @param endDt   结束日期（yyyy-MM-dd）
     * @return 返回
     */
    public static Integer queryWorkdayCount(String startDt, String endDt) {
        return coreService.queryWorkdayCount(startDt, endDt);
    }

    /**
     * 查询指定开始结束日期前闭后闭区间内的工作日每天情况
     *
     * @param startDt 开始日期
     * @param endDt   结束日期
     * @return 返回
     */
    public static Integer queryWorkdayCount(Date startDt, Date endDt) {
        return coreService.queryWorkdayCount(startDt, endDt);
    }

}