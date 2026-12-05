package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.ecif.eccu.microservice.param.MGCU0041.MGCU0041OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.*;
import com.hzbank.risk.newsagent.service.common.persistent.CustService;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CustUtils {

    private static CustService custService;

    private CustUtils() {
    }

    public static void setCustService(CustService custService) {
        CustUtils.custService = custService;
    }

    /**
     * 对公客户基础信息查询
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static CorpBaseInfo findCompanyCustBaseInfo(String custNo) {
        return custService.findCompanyCustBaseInfo(custNo);
    }

    /**
     * 个人客户基础信息查询
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    public static PersBaseInfo findPersonalCustBaseInfo(String custNo) {
        return custService.findPersonalCustBaseInfo(custNo);
    }

    /**
     * 查询客户地址信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    public static List<AddressInfo> findCustAddressInfo(String custNo, String custType) {
        return custService.findCustAddressInfo(custNo, custType);
    }

    /**
     * 查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @param cdNos    指定要查询的客户标识
     * @return 返回
     */
    public static List<CustFlagInfo> findCustFlagInfo(String custNo, String custType, String... cdNos) {
        return custService.findCustFlagInfo(custNo, custType, cdNos);
    }

    /**
     * 维护客户标识信息
     *
     * @param operNo           操作员
     * @param areaCode         网点号
     * @param custNo           客户号
     * @param custType         客户类型
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    public static List<CustFlagInfo> cudCustFlagInfo(String operNo, String areaCode, String custNo, String custType,
                                                     List<CustFlagInfo> custFlagInfoList) {
        return custService.cudCustFlagInfo(operNo, areaCode, custNo, custType, custFlagInfoList);
    }

    /**
     * 查询客户联系信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    public static List<CustContactInfo> findCustContactInfo(String custNo, String custType) {
        return custService.findCustContactInfo(custNo, custType);
    }

    /**
     * 对公客户证件信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static List<CorpCertInfo> findCompanyCustCertificateInfo(String custNo) {
        return custService.findCompanyCustCertificateInfo(custNo);
    }

    /**
     * 个人客户证件信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static List<PersCertInfo> findPersonalCustCertificateInfo(String custNo) {
        return custService.findPersonalCustCertificateInfo(custNo);
    }

    /**
     * 查询个人客户其它信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    public static PersAllOtherInfo findPersonalCustOtherInfo(String custNo) {
        return custService.findPersonalCustOtherInfo(custNo);
    }

    /**
     * 查询对公客户关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static List<CorpRelateInfo> findCompanyCustRelationInfo(String custNo) {
        return custService.findCompanyCustRelationInfo(custNo);
    }

    /**
     * 查询个人客户关联信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    public static List<PersRelateInfo> findPersonalCustRelationInfo(String custNo) {
        return custService.findPersonalCustRelationInfo(custNo);
    }

    /**
     * 创建客户
     *
     * @param operNo                  操作员
     * @param areaCode                网点号
     * @param orgNo                   机构号（选填，主要为了跑批时自定义）
     * @param customerIdNoTypeNameDto 新建客户信息（请按文档填充好必填项）
     * @return 客户号
     */
    public static String createCustInfo(String operNo, String areaCode, String orgNo,
                                        CustomerIdNoTypeNameDTO customerIdNoTypeNameDto) {
        return custService.createCustInfo(operNo, areaCode, orgNo, customerIdNoTypeNameDto);
    }

    /**
     * 查询对公客户分类信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static CorpCateInfo findCompanyCustClassificationInfo(String custNo) {
        return custService.findCompanyCustClassificationInfo(custNo);
    }

    /**
     * 根据证件查询客户号
     *
     * @param certNo   证件号码
     * @param certType 证件类型
     * @return 返回
     */
    public static List<CustomerCommonBaseInfoDTO> findCustNosByCertificates(String certNo, String certType) {
        return custService.findCustNosByCertificates(certNo, certType);
    }

    /**
     * 查询对公客户全部信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static CorpAllInfo findCompanyCustAllInfo(String custNo) {
        return custService.findCompanyCustAllInfo(custNo);
    }

    /**
     * 查询个人客户全部信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    public static PersAllInfo findPersonalCustAllInfo(String custNo) {
        return custService.findPersonalCustAllInfo(custNo);
    }

    /**
     * 查询全部客户信息（不区分对公个人）
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static MGCU0041OutputbodyBusi findCustAllInfo(String custNo) {
        return custService.findCustAllInfo(custNo);
    }

    /**
     * 根据客户名称查对公客户的几个基本信息
     *
     * @param custName 客户名称
     * @return 返回
     */
    public static List<CorpCustInfoDetail> findCompanyCustBaseInfoByCustName(String custName) {
        return custService.findCompanyCustBaseInfoByCustName(custName);
    }

    /**
     * 根据客户名称查个人客户的几个基本信息
     *
     * @param custName 客户名称
     * @return 返回
     */
    public static List<PersCustInfoDetail> findPersonalCustBaseInfoByCustName(String custName) {
        return custService.findPersonalCustBaseInfoByCustName(custName);
    }

    /**
     * 根据客户号查询授予信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static CustomerLoanCreditDTO findCustConferInfo(String custNo) {
        return custService.findCustConferInfo(custNo);
    }

    /**
     * 更新对公授信表里的客户评级结果和违约概率
     *
     * @param latestReptDt   latestReptDt
     * @param orgNo          orgNo
     * @param custNo         custNo
     * @param operrNo        operrNo
     * @param dfltProb       dfltProb
     * @param interRatingLvl interRatingLvl
     * @return 返回
     */
    public static CustomerLoanCreditDTO updateConfer(Date latestReptDt, String orgNo, String custNo, String operrNo,
                                                     BigDecimal dfltProb, String interRatingLvl) {
        return custService.updateConfer(latestReptDt, orgNo, custNo, operrNo, dfltProb, interRatingLvl);
    }

    /**
     * 根据客户号查询数据缺失项
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static List<BsgSysCustinfoResultDTO> dataMissingQuery(String custNo) {
        return custService.dataMissingQuery(custNo);
    }

    /**
     * 判断是否是不良客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static boolean isUndesirableCustomer(String custNo) {
        return custService.isUndesirableCustomer(custNo);
    }

    /**
     * 根据客户号查询是否有审批在途或未确认的变动记录
     *
     * @param custNo 客户号
     * @return 返回找不到符合条件的规则
     */
    public static BsgDataComparison findDataComparison(String custNo) {
        return custService.findDataComparison(custNo);
    }

    /**
     * 根据关联子类型查询对公客户关联信息
     *
     * @param custNo      对公客户号
     * @param relaSubType 关联子类型
     * @return 返回
     */
    public static List<CorpRelateInfo> findCompanyCustRelationInfoByRelaSubType(String custNo, String relaSubType) {
        return custService.findCompanyCustRelationInfoByRelaSubType(custNo, relaSubType);
    }

    /**
     * 客户类型查询
     * <p>
     * 00--个人客户
     * 01--对公客户
     * 02--同业客户
     * 03--客户群客户
     * 04--内部机构客户，客户号为机构名称
     * 05--弱个人客户
     * 06--弱对公客户
     * 07--弱同业客户
     * 08--国家城市区域客户
     * 09--弱海外同业客户
     * <p>
     * 在基础客户管理平台，00/05类型客户在个人客户表能查到，01/02/06/07/09类型客户在对公客户表能查到
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static String findCustType(String custNo) {
        return custService.findCustType(custNo);
    }

    /**
     * 判断客户是否为对公客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static boolean isCompanyCust(String custNo) {
        return custService.isCompanyCust(custNo);
    }

    /**
     * 判断客户是否为同业客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static boolean isInterbankCust(String custNo) {
        return custService.isInterbankCust(custNo);
    }

    /**
     * 判断客户是否为个人客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static boolean isPersonalCust(String custNo) {
        return custService.isPersonalCust(custNo);
    }

    /**
     * 客户类型粗粒度分类查询
     * 由于客户分配平台中客户类型编码分别为个人（01）/对公（02），所以在此统一客户粗粒度分类，详见 CustTypeEnum
     * 00/05类型客户返回个人（01），01/02/06/07/09类型客户返回对公（02），03/04/08类型客户返回其它（00），其它返回空（null）
     *
     * @param custNo 客户号
     * @return 个人（01）/对公（02）/其它（00）/空（null）
     */
    public static String findCoarseGrainedCustType(String custNo) {
        return custService.findCoarseGrainedCustType(custNo);
    }

    /**
     * 自动判断客户类型，查询客户地址信息
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static List<AddressInfo> findCustAddressInfo(String custNo) {
        return custService.findCustAddressInfo(custNo);
    }

    /**
     * 自动判断客户类型，查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static List<CustFlagInfo> findCustFlagInfoWithoutCustType(String custNo, String... cdNos) {
        return custService.findCustFlagInfoWithoutCustType(custNo, cdNos);
    }

    /**
     * 自动判断客户类型，查询对公客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static List<CustFlagInfo> findCompanyCustFlagInfo(String custNo, String... cdNos) {
        return custService.findCompanyCustFlagInfo(custNo, cdNos);
    }

    /**
     * 自动判断客户类型，查询个人客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static List<CustFlagInfo> findPersonalCustFlagInfo(String custNo, String... cdNos) {
        return custService.findPersonalCustFlagInfo(custNo, cdNos);
    }

    /**
     * 自动判断客户类型，查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static Map<String, String> findCustFlagInfoToMap(String custNo, String... cdNos) {
        return custService.findCustFlagInfoToMap(custNo, cdNos);
    }

    /**
     * 自动判断客户类型，查询对公客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static Map<String, String> findCompanyCustFlagInfoToMap(String custNo, String... cdNos) {
        return custService.findCompanyCustFlagInfoToMap(custNo, cdNos);
    }

    /**
     * 自动判断客户类型，查询个人客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    public static Map<String, String> findPersonalCustFlagInfoToMap(String custNo, String... cdNos) {
        return custService.findPersonalCustFlagInfoToMap(custNo, cdNos);
    }

    /**
     * 自动查询操作员网点号，自动查询客户类型，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    public static List<CustFlagInfo> cudCustFlagInfo(String operNo, String custNo, List<CustFlagInfo> custFlagInfoList) {
        return custService.cudCustFlagInfo(operNo, custNo, custFlagInfoList);
    }

    /**
     * 自动查询客户类型，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custType         客户类型
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    public static List<CustFlagInfo> cudCustFlagInfo(String operNo, String custNo, String custType,
                                                     List<CustFlagInfo> custFlagInfoList) {
        return custService.cudCustFlagInfo(operNo, custNo, custType, custFlagInfoList);
    }

    /**
     * 自动查询操作员网点号，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custType         客户类型
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    public static List<CustFlagInfo> cudCustFlagInfo(List<CustFlagInfo> custFlagInfoList, String operNo, String custNo,
                                                     String custType) {
        return custService.cudCustFlagInfo(custFlagInfoList, operNo, custNo, custType);
    }

    /**
     * 自动判断客户类型，查询客户联系信息
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static List<CustContactInfo> findCustContactInfo(String custNo) {
        return custService.findCustContactInfo(custNo);
    }

    /**
     * 获取对私客户手机号
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static String findCustPhoneNumber(String custNo) {
        return custService.findCustPhoneNumber(custNo);
    }

    /**
     * 根据对公客户号和证件类型查询证件信息
     *
     * @param custNo   对公客户号
     * @param certType 证件类型
     * @return 返回
     */
    public static CorpCertInfo findCompanyCustCertificateInfoByCertType(String custNo, String certType) {
        return custService.findCompanyCustCertificateInfoByCertType(custNo, certType);
    }

    /**
     * 根据个人客户号和证件类型查询证件信息
     *
     * @param custNo   个人客户号
     * @param certType 证件类型
     * @return 返回
     */
    public static PersCertInfo findPersonalCustCertificateInfoByCertType(String custNo, String certType) {
        return custService.findPersonalCustCertificateInfoByCertType(custNo, certType);
    }

    /**
     * 查询对公客户股东关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static List<CorpRelateInfo> findCompanyCustShareholderRelationInfo(String custNo) {
        return custService.findCompanyCustShareholderRelationInfo(custNo);
    }

    /**
     * 查询对公客户高管关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    public static List<CorpRelateInfo> findCompanyCustSeniorManagerRelationInfo(String custNo) {
        return custService.findCompanyCustSeniorManagerRelationInfo(custNo);
    }

    /**
     * 个人客户黑名单校验
     *
     * @param custName 个人客户名称
     * @param certType 证件类型
     * @param certNo   证件号
     * @return 返回
     */
    public static boolean checkBlack(String custName, String certType, String certNo) {
        return custService.checkBlack(custName, certType, certNo);
    }

    /**
     * 对公客户黑名单校验
     *
     * @param type     类型，不传默认值：2
     * @param custName 对公客户名称
     * @return 返回 Map<对公客户名称, 是否是黑名单>
     */
    public static Map<String, Boolean> checkBlack(String type, String... custName) {
        return custService.checkBlack(type, custName);
    }

    /**
     * 自动查询操作员网点号，创建客户
     *
     * @param operNo                  操作员
     * @param customerIdNoTypeNameDto 新建客户信息（请按文档填充好必填项）
     * @return 客户号
     */
    public static String createCustInfo(String operNo, CustomerIdNoTypeNameDTO customerIdNoTypeNameDto) {
        return custService.createCustInfo(operNo, customerIdNoTypeNameDto);
    }

    /**
     * 自动判断客户类型，判断客户是否存在
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static boolean isCustExist(String custNo) {
        return custService.isCustExist(custNo);
    }

    /**
     * 根据客户号翻译客户名称
     *
     * @param custNo 客户号
     * @return 返回
     */
    public static String findCustNameByCustNo(String custNo) {
        return custService.findCustNameByCustNo(custNo);
    }

}
