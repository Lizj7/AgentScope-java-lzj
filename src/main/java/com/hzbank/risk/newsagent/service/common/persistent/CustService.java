package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.ecif.eccu.microservice.param.MGCU0041.MGCU0041OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.*;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface CustService {

    /**
     * 对公客户基础信息查询
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    CorpBaseInfo findCompanyCustBaseInfo(String custNo);

    /**
     * 个人客户基础信息查询
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    PersBaseInfo findPersonalCustBaseInfo(String custNo);

    /**
     * 查询客户地址信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    List<AddressInfo> findCustAddressInfo(String custNo, String custType);

    /**
     * 查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @param cdNos    指定要查询的客户标识
     * @return 返回
     */
    List<CustFlagInfo> findCustFlagInfo(String custNo, String custType, String... cdNos);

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
    List<CustFlagInfo> cudCustFlagInfo(String operNo, String areaCode, String custNo, String custType,
                                       List<CustFlagInfo> custFlagInfoList);

    /**
     * 查询客户联系信息
     *
     * @param custNo   客户号
     * @param custType 客户类型
     * @return 返回
     */
    List<CustContactInfo> findCustContactInfo(String custNo, String custType);

    /**
     * 对公客户证件信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    List<CorpCertInfo> findCompanyCustCertificateInfo(String custNo);

    /**
     * 个人客户证件信息查询
     *
     * @param custNo 客户号
     * @return 返回
     */
    List<PersCertInfo> findPersonalCustCertificateInfo(String custNo);

    /**
     * 查询个人客户其它信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    PersAllOtherInfo findPersonalCustOtherInfo(String custNo);

    /**
     * 查询对公客户关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    List<CorpRelateInfo> findCompanyCustRelationInfo(String custNo);

    /**
     * 查询个人客户关联信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    List<PersRelateInfo> findPersonalCustRelationInfo(String custNo);

    /**
     * 创建客户
     *
     * @param operNo                  操作员
     * @param areaCode                网点号
     * @param orgNo                   机构号（选填，主要为了跑批时自定义）
     * @param customerIdNoTypeNameDto 新建客户信息（请按文档填充好必填项）
     * @return 客户号
     */
    String createCustInfo(String operNo, String areaCode, String orgNo, CustomerIdNoTypeNameDTO customerIdNoTypeNameDto);

    /**
     * 查询对公客户分类信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    CorpCateInfo findCompanyCustClassificationInfo(String custNo);

    /**
     * 根据证件查询客户号
     *
     * @param certNo   证件号码
     * @param certType 证件类型
     * @return 返回
     */
    List<CustomerCommonBaseInfoDTO> findCustNosByCertificates(String certNo, String certType);

    /**
     * 查询对公客户全部信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    CorpAllInfo findCompanyCustAllInfo(String custNo);

    /**
     * 查询个人客户全部信息
     *
     * @param custNo 个人客户号
     * @return 返回
     */
    PersAllInfo findPersonalCustAllInfo(String custNo);

    /**
     * 查询全部客户信息（不区分对公个人）
     *
     * @param custNo 客户号
     * @return 返回
     */
    MGCU0041OutputbodyBusi findCustAllInfo(String custNo);

    /**
     * 根据客户名称查对公客户的几个基本信息
     *
     * @param custName 客户名称
     * @return 返回
     */
    List<CorpCustInfoDetail> findCompanyCustBaseInfoByCustName(String custName);

    /**
     * 根据客户名称查个人客户的几个基本信息
     *
     * @param custName 客户名称
     * @return 返回
     */
    List<PersCustInfoDetail> findPersonalCustBaseInfoByCustName(String custName);

    /**
     * 根据客户号查询授予信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    CustomerLoanCreditDTO findCustConferInfo(String custNo);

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
    CustomerLoanCreditDTO updateConfer(Date latestReptDt, String orgNo, String custNo, String operrNo,
                                       BigDecimal dfltProb, String interRatingLvl);

    /**
     * 根据客户号查询数据缺失项
     *
     * @param custNo 客户号
     * @return 返回
     */
    List<BsgSysCustinfoResultDTO> dataMissingQuery(String custNo);

    /**
     * 判断是否是不良客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    boolean isUndesirableCustomer(String custNo);

    /**
     * 根据客户号查询是否有审批在途或未确认的变动记录
     *
     * @param custNo 客户号
     * @return 返回找不到符合条件的规则
     */
    BsgDataComparison findDataComparison(String custNo);

    /**
     * 根据关联子类型查询对公客户关联信息
     *
     * @param custNo      对公客户号
     * @param relaSubType 关联子类型
     * @return 返回
     */
    List<CorpRelateInfo> findCompanyCustRelationInfoByRelaSubType(String custNo, String relaSubType);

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
    String findCustType(String custNo);

    /**
     * 判断客户是否为对公客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    boolean isCompanyCust(String custNo);

    /**
     * 判断客户是否为同业客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    boolean isInterbankCust(String custNo);

    /**
     * 判断客户是否为个人客户
     *
     * @param custNo 客户号
     * @return 返回
     */
    boolean isPersonalCust(String custNo);

    /**
     * 客户类型粗粒度分类查询
     * 由于客户分配平台中客户类型编码分别为个人（01）/对公（02），所以在此统一客户粗粒度分类，详见 CustTypeEnum
     * 00/05类型客户返回个人（01），01/02/06/07/09类型客户返回对公（02），03/04/08类型客户返回其它（00），其它返回空（null）
     *
     * @param custNo 客户号
     * @return 个人（01）/对公（02）/其它（00）/空（null）
     */
    String findCoarseGrainedCustType(String custNo);

    /**
     * 自动判断客户类型，查询客户地址信息
     *
     * @param custNo 客户号
     * @return 返回
     */
    List<AddressInfo> findCustAddressInfo(String custNo);

    /**
     * 自动判断客户类型，查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    List<CustFlagInfo> findCustFlagInfoWithoutCustType(String custNo, String... cdNos);

    /**
     * 自动判断客户类型，查询对公客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    List<CustFlagInfo> findCompanyCustFlagInfo(String custNo, String... cdNos);

    /**
     * 自动判断客户类型，查询个人客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    List<CustFlagInfo> findPersonalCustFlagInfo(String custNo, String... cdNos);

    /**
     * 自动判断客户类型，查询客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    Map<String, String> findCustFlagInfoToMap(String custNo, String... cdNos);

    /**
     * 自动判断客户类型，查询对公客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    Map<String, String> findCompanyCustFlagInfoToMap(String custNo, String... cdNos);

    /**
     * 自动判断客户类型，查询个人客户标识信息
     * 标识编号数组为空，返回全部客户标识信息，否则返回标识编号数组中的客户标识信息
     *
     * @param custNo 客户号
     * @param cdNos  标识编号数组
     * @return 返回
     */
    Map<String, String> findPersonalCustFlagInfoToMap(String custNo, String... cdNos);

    /**
     * 自动查询操作员网点号，自动查询客户类型，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    List<CustFlagInfo> cudCustFlagInfo(String operNo, String custNo, List<CustFlagInfo> custFlagInfoList);

    /**
     * 自动查询客户类型，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custType         客户类型
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    List<CustFlagInfo> cudCustFlagInfo(String operNo, String custNo, String custType,
                                       List<CustFlagInfo> custFlagInfoList);

    /**
     * 自动查询操作员网点号，维护客户标识信息
     *
     * @param operNo           操作员
     * @param custNo           客户号
     * @param custType         客户类型
     * @param custFlagInfoList 标志信息列表
     * @return 返回
     */
    List<CustFlagInfo> cudCustFlagInfo(List<CustFlagInfo> custFlagInfoList, String operNo, String custNo,
                                       String custType);

    /**
     * 自动判断客户类型，查询客户联系信息
     *
     * @param custNo 客户号
     * @return 返回
     */
    List<CustContactInfo> findCustContactInfo(String custNo);

    /**
     * 获取对私客户手机号
     *
     * @param custNo 客户号
     * @return 返回
     */
    String findCustPhoneNumber(String custNo);

    /**
     * 根据对公客户号和证件类型查询证件信息
     *
     * @param custNo   对公客户号
     * @param certType 证件类型
     * @return 返回
     */
    CorpCertInfo findCompanyCustCertificateInfoByCertType(String custNo, String certType);

    /**
     * 根据个人客户号和证件类型查询证件信息
     *
     * @param custNo   个人客户号
     * @param certType 证件类型
     * @return 返回
     */
    PersCertInfo findPersonalCustCertificateInfoByCertType(String custNo, String certType);

    /**
     * 查询对公客户股东关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    List<CorpRelateInfo> findCompanyCustShareholderRelationInfo(String custNo);

    /**
     * 查询对公客户高管关联信息
     *
     * @param custNo 对公客户号
     * @return 返回
     */
    List<CorpRelateInfo> findCompanyCustSeniorManagerRelationInfo(String custNo);

    /**
     * 个人客户黑名单校验
     *
     * @param custName 个人客户名称
     * @param certType 证件类型
     * @param certNo   证件号
     * @return 返回
     */
    boolean checkBlack(String custName, String certType, String certNo);

    /**
     * 对公客户黑名单校验
     *
     * @param type     类型，不传默认值：2
     * @param custName 对公客户名称
     * @return 返回 Map<对公客户名称, 是否是黑名单>
     */
    Map<String, Boolean> checkBlack(String type, String... custName);

    /**
     * 自动查询操作员网点号，创建客户
     *
     * @param operNo                  操作员
     * @param customerIdNoTypeNameDto 新建客户信息（请按文档填充好必填项）
     * @return 客户号
     */
    String createCustInfo(String operNo, CustomerIdNoTypeNameDTO customerIdNoTypeNameDto);

    /**
     * 自动判断客户类型，判断客户是否存在
     *
     * @param custNo 客户号
     * @return 返回
     */
    boolean isCustExist(String custNo);

    /**
     * 根据客户号翻译客户名称
     *
     * @param custNo 客户号
     * @return 返回
     */
    String findCustNameByCustNo(String custNo);

}
