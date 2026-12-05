package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.enums.cust.UpdateTypeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.CustManageService;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustRelaDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustomerQueryDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.UpdateDto;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CustManageUtils {

    private static CustManageService custManageService;

    private CustManageUtils() {
    }

    public static void setCustManageService(CustManageService custManageService) {
        CustManageUtils.custManageService = custManageService;
    }

    /**
     * 自动判断粗粒度客户类型，客户主办信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static CustRelaDetail custRelaQuery(String custNo) {
        return custManageService.custRelaQuery(custNo);
    }

    /**
     * 自动判断粗粒度客户类型，客户主办信息查询
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    public static CustRelaDetail custRelaQueryByCustType(String custNo, String custType) {
        return custManageService.custRelaQueryByCustType(custNo, custType);
    }

    /**
     * 客户主办信息查询
     *
     * @param custNo                客户号
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    public static CustRelaDetail custRelaQueryByCoarseGrained(String custNo, String coarseGrainedCustType) {
        return custManageService.custRelaQueryByCoarseGrained(custNo, coarseGrainedCustType);
    }

    /**
     * 客户主办信息查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetail 客户信息集合
     * @return 返回
     */
    public static CustRelaDetail custRelaQueryByObject(CustomerQueryDetail customerQueryDetail) {
        return custManageService.custRelaQueryByObject(customerQueryDetail);
    }

    /**
     * 自动判断粗粒度客户类型，客户主办信息批量查询
     *
     * @param custNos 客户号集合
     * @return 返回
     */
    public static List<CustRelaDetail> custRelaQuery(List<String> custNos) {
        return custManageService.custRelaQuery(custNos);
    }

    /**
     * 自动判断粗粒度客户类型，客户主办信息批量查询
     *
     * @param custNos  客户号集合
     * @param custType 客户类型
     * @return 返回
     */
    public static List<CustRelaDetail> custRelaQueryByCustType(List<String> custNos, String custType) {
        return custManageService.custRelaQueryByCustType(custNos, custType);
    }

    /**
     * 客户主办信息批量查询
     *
     * @param custNos               客户号集合
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    public static List<CustRelaDetail> custRelaQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType) {
        return custManageService.custRelaQueryByCoarseGrained(custNos, coarseGrainedCustType);
    }

    /**
     * 客户主办信息批量查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetailList 客户信息集合
     * @return 返回
     */
    public static List<CustRelaDetail> custRelaQueryByObject(List<CustomerQueryDetail> customerQueryDetailList) {
        return custManageService.custRelaQueryByObject(customerQueryDetailList);
    }

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static CustRelaDetail custSaleQuery(String custNo) {
        return custManageService.custSaleQuery(custNo);
    }

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息查询
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    public static CustRelaDetail custSaleQueryByCustType(String custNo, String custType) {
        return custManageService.custSaleQueryByCustType(custNo, custType);
    }

    /**
     * 客户经营性主办信息查询
     *
     * @param custNo                客户号
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    public static CustRelaDetail custSaleQueryByCoarseGrained(String custNo, String coarseGrainedCustType) {
        return custManageService.custSaleQueryByCoarseGrained(custNo, coarseGrainedCustType);
    }

    /**
     * 客户经营性主办信息查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetail 客户信息集合
     * @return 返回
     */
    public static CustRelaDetail custSaleQueryByObject(CustomerQueryDetail customerQueryDetail) {
        return custManageService.custSaleQueryByObject(customerQueryDetail);
    }

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息批量查询
     *
     * @param custNos 客户号集合
     * @return 返回
     */
    public static List<CustRelaDetail> custSaleQuery(List<String> custNos) {
        return custManageService.custSaleQuery(custNos);
    }

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息批量查询
     *
     * @param custNos  客户号集合
     * @param custType 客户类型
     * @return 返回
     */
    public static List<CustRelaDetail> custSaleQueryByCustType(List<String> custNos, String custType) {
        return custManageService.custSaleQueryByCustType(custNos, custType);
    }

    /**
     * 客户经营性主办信息批量查询
     *
     * @param custNos               客户号集合
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    public static List<CustRelaDetail> custSaleQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType) {
        return custManageService.custSaleQueryByCoarseGrained(custNos, coarseGrainedCustType);
    }

    /**
     * 客户经营性主办信息批量查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetailList 客户信息集合
     * @return 返回
     */
    public static List<CustRelaDetail> custSaleQueryByObject(List<CustomerQueryDetail> customerQueryDetailList) {
        return custManageService.custSaleQueryByObject(customerQueryDetailList);
    }

    /**
     * 经营性主办调整，根据客户号及其他信息，更新经营性主办关系
     * <p>
     * UpdateDto--具体看文档说明
     *
     * @param updateDto      经营性主办分配信息
     * @param updateTypeEnum 变更场景
     * @return 返回
     */
    public static boolean custSaleAjust(UpdateDto updateDto, UpdateTypeEnum updateTypeEnum) {
        return custManageService.custSaleAjust(updateDto, updateTypeEnum);
    }

    /**
     * 经营性主办调整，根据客户号及其他信息，批量更新经营性主办关系
     * <p>
     * UpdateDto--具体看文档说明
     *
     * @param updateDtoList  经营性主办分配信息集合
     * @param updateTypeEnum 变更场景
     * @return 返回
     */
    public static boolean custSaleAjust(List<UpdateDto> updateDtoList, UpdateTypeEnum updateTypeEnum) {
        return custManageService.custSaleAjust(updateDtoList, updateTypeEnum);
    }

}
