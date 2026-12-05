package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.enums.cust.UpdateTypeEnum;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustRelaDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustomerQueryDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.UpdateDto;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface CustManageService {

    /**
     * 自动判断粗粒度客户类型，客户主办信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    CustRelaDetail custRelaQuery(String custNo);

    /**
     * 自动判断粗粒度客户类型，客户主办信息查询
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    CustRelaDetail custRelaQueryByCustType(String custNo, String custType);

    /**
     * 客户主办信息查询
     *
     * @param custNo                客户号
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    CustRelaDetail custRelaQueryByCoarseGrained(String custNo, String coarseGrainedCustType);

    /**
     * 客户主办信息查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetail 客户信息集合
     * @return 返回
     */
    CustRelaDetail custRelaQueryByObject(CustomerQueryDetail customerQueryDetail);

    /**
     * 自动判断粗粒度客户类型，客户主办信息批量查询
     *
     * @param custNos 客户号集合
     * @return 返回
     */
    List<CustRelaDetail> custRelaQuery(List<String> custNos);

    /**
     * 自动判断粗粒度客户类型，客户主办信息批量查询
     *
     * @param custNos  客户号集合
     * @param custType 客户类型
     * @return 返回
     */
    List<CustRelaDetail> custRelaQueryByCustType(List<String> custNos, String custType);

    /**
     * 客户主办信息批量查询
     *
     * @param custNos               客户号集合
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    List<CustRelaDetail> custRelaQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType);

    /**
     * 客户主办信息批量查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetailList 客户信息集合
     * @return 返回
     */
    List<CustRelaDetail> custRelaQueryByObject(List<CustomerQueryDetail> customerQueryDetailList);

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    CustRelaDetail custSaleQuery(String custNo);

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息查询
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    CustRelaDetail custSaleQueryByCustType(String custNo, String custType);

    /**
     * 客户经营性主办信息查询
     *
     * @param custNo                客户号
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    CustRelaDetail custSaleQueryByCoarseGrained(String custNo, String coarseGrainedCustType);

    /**
     * 客户经营性主办信息查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetail 客户信息集合
     * @return 返回
     */
    CustRelaDetail custSaleQueryByObject(CustomerQueryDetail customerQueryDetail);

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息批量查询
     *
     * @param custNos 客户号集合
     * @return 返回
     */
    List<CustRelaDetail> custSaleQuery(List<String> custNos);

    /**
     * 自动判断粗粒度客户类型，客户经营性主办信息批量查询
     *
     * @param custNos  客户号集合
     * @param custType 客户类型
     * @return 返回
     */
    List<CustRelaDetail> custSaleQueryByCustType(List<String> custNos, String custType);

    /**
     * 客户经营性主办信息批量查询
     *
     * @param custNos               客户号集合
     * @param coarseGrainedCustType 粗粒度客户类型
     * @return 返回
     */
    List<CustRelaDetail> custSaleQueryByCoarseGrained(List<String> custNos, String coarseGrainedCustType);

    /**
     * 客户经营性主办信息批量查询
     * <p>
     * customerNo--客户编号--必输项
     * customerType--粗粒度客户类型--必输项
     *
     * @param customerQueryDetailList 客户信息集合
     * @return 返回
     */
    List<CustRelaDetail> custSaleQueryByObject(List<CustomerQueryDetail> customerQueryDetailList);

    /**
     * 经营性主办调整，根据客户号及其他信息，更新经营性主办关系
     * <p>
     * UpdateDto--具体看文档说明
     *
     * @param updateDto      经营性主办分配信息
     * @param updateTypeEnum 变更场景
     * @return 返回
     */
    boolean custSaleAjust(UpdateDto updateDto, UpdateTypeEnum updateTypeEnum);

    /**
     * 经营性主办调整，根据客户号及其他信息，批量更新经营性主办关系
     * <p>
     * UpdateDto--具体看文档说明
     *
     * @param updateDtoList  经营性主办分配信息集合
     * @param updateTypeEnum 变更场景
     * @return 返回
     */
    boolean custSaleAjust(List<UpdateDto> updateDtoList, UpdateTypeEnum updateTypeEnum);

}
