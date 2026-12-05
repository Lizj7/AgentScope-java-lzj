package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.PhoneUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.hzbank.ecif.eccu.microservice.param.MGCU0001.MGCU0001OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0002.MGCU0002OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0004.MGCU0004OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0006.MGCU0006InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0006.MGCU0006OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0007.MGCU0007InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0007.MGCU0007OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0008.MGCU0008OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0010.MGCU0010OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0011.MGCU0011OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0016.MGCU0016OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0017.MGCU0017OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0018.MGCU0018OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0020.MGCU0020InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0020.MGCU0020OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0021.MGCU0021InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0021.MGCU0021OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0022.MGCU0022OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0034.MGCU0034OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0035.MGCU0035OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0038.MGCU0038OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0040.MGCU0040OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0041.MGCU0041OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0042.MGCU0042OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0043.MGCU0043OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0044.MGCU0044OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0045.MGCU0045InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0045.MGCU0045OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0047.MGCU0047OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0048.MGCU0048OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0051.MGCU0051OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0055.MGCU0055OutputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.*;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.heagle.response.SysRspHead;
import com.hzbank.risk.newsagent.client.feign.common.CustFeignService;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.enums.cust.CustTypeEnum;
import com.hzbank.risk.newsagent.enums.cust.RelaSubTypeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.CustService;
import com.hzbank.risk.newsagent.service.common.persistent.OperService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.risk.newsagent.util.SpringContextUtils;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSimpleDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author yf014
 */
@Slf4j
@Service("custService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustServiceImpl implements CustService {

    private final static String MGCU_SUCCESS_CODE = "00000000000";

    private final static String CHNL_NO = "您的服务在核心登记的渠道号";

    private final OperService operService;

    private final CustFeignService custFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (Objects.isNull(resultObject) || resultObject.isFail()) {
            log.error("获取客户数据的公共模块接口失败！");
            return null;
        }
        return resultObject.getResult();
    }

    private Object getBodyBusi(CommonCustQuery commonCustQuery, String custInterface) {
        commonCustQuery.setSrcChnlNo(CHNL_NO);
        Object bodyBusi = getBodyBusi(getResult(custFeignService.findCustInfoByCustDto(commonCustQuery, custInterface)));
        if (Objects.isNull(bodyBusi)) {
            log.error("获取客户信息入参，commonCustQuery：{}，custInterface：{}", JSON.toJSONString(commonCustQuery), custInterface);
        }
        return bodyBusi;
    }

    private Object getBodyBusiByCustNo(String custNo, String custInterface) {
        CustSimpleDTO custSimpleDto = CustSimpleDTO.builder().custNo(custNo).custInterface(custInterface)
                .chnlNo(CHNL_NO).build();
        Object bodyBusi = getBodyBusi(getResult(custFeignService.findCustInfoByCustNo(custSimpleDto)));
        if (Objects.isNull(bodyBusi)) {
            log.error("获取客户信息入参，custNo：{}，custInterface：{}", custNo, custInterface);
        }
        return bodyBusi;
    }

    private Object getBodyBusiByCustNoAndCustType(String custNo, String custType, String custInterface) {
        CustSimpleDTO custSimpleDto = CustSimpleDTO.builder().custNo(custNo).custType(custType)
                .custInterface(custInterface).chnlNo(CHNL_NO).build();
        Object bodyBusi = getBodyBusi(getResult(custFeignService.findCustInfoByCustNoAndCustType(custSimpleDto)));
        if (Objects.isNull(bodyBusi)) {
            log.error("获取客户信息入参，custNo：{}，custType：{}，custInterface：{}", custNo, custType, custInterface);
        }
        return bodyBusi;
    }

    private Object getBodyBusiByCustNoAndTransCd(String custNo, String transCd, String custInterface) {
        CustSimpleDTO custSimpleDto = CustSimpleDTO.builder().custNo(custNo).transCd(transCd)
                .custInterface(custInterface).chnlNo(CHNL_NO).build();
        Object bodyBusi = getBodyBusi(getResult(custFeignService.findCustInfoByCustNoAndTransCd(custSimpleDto)));
        if (Objects.isNull(bodyBusi)) {
            log.error("获取客户信息入参，custNo：{}，transCd：{}，custInterface：{}", custNo, transCd, custInterface);
        }
        return bodyBusi;
    }

    private Object getBodyBusiByCustNoAndRelaSubType(String custNo, String relaSubType, String custInterface) {
        CustSimpleDTO custSimpleDto = CustSimpleDTO.builder().custNo(custNo).relaSubType(relaSubType)
                .custInterface(custInterface).chnlNo(CHNL_NO).build();
        Object bodyBusi = getBodyBusi(getResult(custFeignService.findCustInfoByCustNoAndRelaSubType(custSimpleDto)));
        if (Objects.isNull(bodyBusi)) {
            log.error("获取客户信息入参，custNo：{}，relaSubType：{}，custInterface：{}", custNo, relaSubType, custInterface);
        }
        return bodyBusi;
    }

    private Object getBodyBusi(HeagleOutput heagleOutput) {
        if (Objects.isNull(heagleOutput)) {
            log.error("获取基础客户管理平台返回数据 HeagleOutput 失败！");
            return null;
        }
        SysRspHead sysRspHead = heagleOutput.getSysRspHead();
        if (Objects.isNull(sysRspHead)) {
            log.error("获取基础客户管理平台返回数据 SysRspHead 失败！");
            return null;
        }
        if (!StrUtil.equals(sysRspHead.getCode(), MGCU_SUCCESS_CODE)) {
            log.error("基础客户管理平台异常，错误码：{}，错误信息：{}", sysRspHead.getCode(), sysRspHead.getMessage());
            return null;
        }
        if (Objects.isNull(heagleOutput.getBodyBusi())) {
            log.error("获取基础客户管理平台返回数据 BodyBusi 失败！");
            return null;
        }
        return JSON.toJSON(heagleOutput.getBodyBusi());
    }

    @Override
    public CorpBaseInfo findCompanyCustBaseInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0001");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0001OutputbodyBusi mgcu0001OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0001OutputbodyBusi.class);
        return mgcu0001OutputbodyBusi.getCorpBaseInfo();
    }

    @Override
    public PersBaseInfo findPersonalCustBaseInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0002");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0002OutputbodyBusi mgcu0002OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0002OutputbodyBusi.class);
        return mgcu0002OutputbodyBusi.getPersBaseInfo();
    }

    @Override
    public List<AddressInfo> findCustAddressInfo(String custNo, String custType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        commonCustQuery.setCustType(custType);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0004");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0004OutputbodyBusi mgcu0004OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0004OutputbodyBusi.class);
        List<AddressInfo> addressInfoList = mgcu0004OutputbodyBusi.getAddressInfoList();
        return CollUtil.isEmpty(addressInfoList) ? CollUtil.newArrayList() : addressInfoList;
    }

    @Override
    public List<CustFlagInfo> findCustFlagInfo(String custNo, String custType, String... cdNos) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        commonCustQuery.setCustType(custType);
        commonCustQuery.setSrcChnlNo(CHNL_NO);
        MGCU0006InputbodyBusi mgcu0006InputbodyBusi = new MGCU0006InputbodyBusi();
        mgcu0006InputbodyBusi.setCommonCustQuery(commonCustQuery);
        if (ArrayUtil.isNotEmpty(cdNos)) {
            mgcu0006InputbodyBusi.setCustFlagList(Arrays.stream(cdNos).toList());
        }
        Object bodyBusi = getBodyBusi(
                getResult(
                        custFeignService.findCustFlagInfo(mgcu0006InputbodyBusi)
                )
        );
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0006OutputbodyBusi mgcu0006OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0006OutputbodyBusi.class);
        List<CustFlagInfo> custFlagInfoList = mgcu0006OutputbodyBusi.getCustFlagInfoList();
        return CollUtil.isEmpty(custFlagInfoList) ? CollUtil.newArrayList() : custFlagInfoList;
    }

    @Override
    public List<CustFlagInfo> cudCustFlagInfo(String operNo, String areaCode, String custNo, String custType,
                                              List<CustFlagInfo> custFlagInfoList) {
        if (StrUtil.isBlank(operNo) || StrUtil.isBlank(areaCode) || StrUtil.isBlank(custNo)
                || StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        commonCustQuery.setCustType(custType);
        commonCustQuery.setSrcChnlNo(CHNL_NO);
        MGCU0007InputbodyBusi mgcu0007InputbodyBusi = new MGCU0007InputbodyBusi();
        mgcu0007InputbodyBusi.setCommonCustQuery(commonCustQuery);
        mgcu0007InputbodyBusi.setCustFlagInfoList(custFlagInfoList);
        Object bodyBusi = getBodyBusi(
                getResult(
                        custFeignService.cudCustFlagInfo(mgcu0007InputbodyBusi, operNo, areaCode)
                )
        );
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0007OutputbodyBusi mgcu0007OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0007OutputbodyBusi.class);
        custFlagInfoList = mgcu0007OutputbodyBusi.getCustFlagInfoList();
        return CollUtil.isEmpty(custFlagInfoList) ? CollUtil.newArrayList() : custFlagInfoList;
    }

    @Override
    public List<CustContactInfo> findCustContactInfo(String custNo, String custType) {
        if (StrUtil.isBlank(custNo) || StrUtil.isBlank(custType)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        commonCustQuery.setCustType(custType);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0008");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0008OutputbodyBusi mgcu0008OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0008OutputbodyBusi.class);
        List<CustContactInfo> custContactInfoList = mgcu0008OutputbodyBusi.getCustContactInfoList();
        return CollUtil.isEmpty(custContactInfoList) ? CollUtil.newArrayList() : custContactInfoList;
    }

    @Override
    public List<CorpCertInfo> findCompanyCustCertificateInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0010");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0010OutputbodyBusi mgcu0010OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0010OutputbodyBusi.class);
        List<CorpCertInfo> corpCertInfoList = mgcu0010OutputbodyBusi.getCorpCertInfoList();
        return CollUtil.isEmpty(corpCertInfoList) ? CollUtil.newArrayList() : corpCertInfoList;
    }

    @Override
    public List<PersCertInfo> findPersonalCustCertificateInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0011");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0011OutputbodyBusi mgcu0011OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0011OutputbodyBusi.class);
        List<PersCertInfo> persCertInfoList = mgcu0011OutputbodyBusi.getPersCertInfoList();
        return CollUtil.isEmpty(persCertInfoList) ? CollUtil.newArrayList() : persCertInfoList;
    }

    @Override
    public PersAllOtherInfo findPersonalCustOtherInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (!CustTypeEnum.isPersonalCust(custType)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNoAndCustType(custNo, custType, "MGCU0016");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0016OutputbodyBusi mgcu0016OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0016OutputbodyBusi.class);
        return mgcu0016OutputbodyBusi.getPersAllOtherInfo();
    }

    @Override
    public List<CorpRelateInfo> findCompanyCustRelationInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0017");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0017OutputbodyBusi mgcu0017OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0017OutputbodyBusi.class);
        List<CorpRelateInfo> corpRelateInfoList = mgcu0017OutputbodyBusi.getCorpRelateInfoList();
        return CollUtil.isEmpty(corpRelateInfoList) ? CollUtil.newArrayList() : corpRelateInfoList;
    }

    @Override
    public List<PersRelateInfo> findPersonalCustRelationInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0018");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0018OutputbodyBusi mgcu0018OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0018OutputbodyBusi.class);
        List<PersRelateInfo> persRelateInfos = mgcu0018OutputbodyBusi.getPersRelateInfos();
        return CollUtil.isEmpty(persRelateInfos) ? CollUtil.newArrayList() : persRelateInfos;
    }

    private MGCU0020OutputbodyBusi checkBlack(MGCU0020InputbodyBusi mgcu0020InputbodyBusi) {
        if (Objects.isNull(mgcu0020InputbodyBusi)) {
            return null;
        }
        Object bodyBusi = getBodyBusi(getResult(custFeignService.checkBlack(mgcu0020InputbodyBusi)));
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        return JSON.parseObject(JSON.toJSONString(bodyBusi), MGCU0020OutputbodyBusi.class);
    }

    @Override
    public String createCustInfo(String operNo, String areaCode, String orgNo,
                                 CustomerIdNoTypeNameDTO customerIdNoTypeNameDto) {
        if (StrUtil.isBlank(operNo) || StrUtil.isBlank(areaCode) || Objects.isNull(customerIdNoTypeNameDto)) {
            return null;
        }
        MGCU0021InputbodyBusi mgcu0021InputbodyBusi = new MGCU0021InputbodyBusi();
        mgcu0021InputbodyBusi.setOrgNo(orgNo);
        mgcu0021InputbodyBusi.setCustomerIdNoTypeNameDTO(customerIdNoTypeNameDto);
        mgcu0021InputbodyBusi.setChnlNo(CHNL_NO);
        Object bodyBusi = getBodyBusi(
                getResult(
                        custFeignService.createCustInfo(mgcu0021InputbodyBusi, operNo, areaCode)
                )
        );
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0021OutputbodyBusi mgcu0021OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0021OutputbodyBusi.class);
        return mgcu0021OutputbodyBusi.getCustNo();
    }

    @Override
    public CorpCateInfo findCompanyCustClassificationInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0022");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0022OutputbodyBusi mgcu0022OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0022OutputbodyBusi.class);
        return mgcu0022OutputbodyBusi.getCorpCateInfo();
    }

    private MGCU0034OutputbodyBusi findMgcu0034OutputbodyBusi(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0034");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        return JSON.parseObject(JSON.toJSONString(bodyBusi), MGCU0034OutputbodyBusi.class);
    }

    @Override
    public List<CustomerCommonBaseInfoDTO> findCustNosByCertificates(String certNo, String certType) {
        if (StrUtil.isBlank(certNo) || StrUtil.isBlank(certType)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCertType(certType);
        commonCustQuery.setCertNo(certNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0035");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0035OutputbodyBusi mgcu0035OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0035OutputbodyBusi.class);
        List<CustomerCommonBaseInfoDTO> customerCommonBaseInfoList = mgcu0035OutputbodyBusi
                .getCustomerCommonBaseInfoList();
        return CollUtil.isEmpty(customerCommonBaseInfoList) ? CollUtil.newArrayList() : customerCommonBaseInfoList;
    }

    @Override
    public CorpAllInfo findCompanyCustAllInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNoAndTransCd(custNo, "CIF00001", "MGCU0038");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0038OutputbodyBusi mgcu0038OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0038OutputbodyBusi.class);
        return mgcu0038OutputbodyBusi.getCorpAllInfo();
    }

    @Override
    public PersAllInfo findPersonalCustAllInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNoAndTransCd(custNo, "CIF00001", "MGCU0040");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0040OutputbodyBusi mgcu0040OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0040OutputbodyBusi.class);
        return mgcu0040OutputbodyBusi.getPersAllInfo();
    }

    @Override
    public MGCU0041OutputbodyBusi findCustAllInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustNo(custNo);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0041");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        return JSON.parseObject(JSON.toJSONString(bodyBusi), MGCU0041OutputbodyBusi.class);
    }

    @Override
    public List<CorpCustInfoDetail> findCompanyCustBaseInfoByCustName(String custName) {
        if (StrUtil.isBlank(custName)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustName(custName);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0042");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0042OutputbodyBusi mgcu0042OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0042OutputbodyBusi.class);
        List<CorpCustInfoDetail> corpCustInfoDetailList = mgcu0042OutputbodyBusi.getCorpCustInfoDetailList();
        return CollUtil.isEmpty(corpCustInfoDetailList) ? CollUtil.newArrayList() : corpCustInfoDetailList;
    }

    @Override
    public List<PersCustInfoDetail> findPersonalCustBaseInfoByCustName(String custName) {
        if (StrUtil.isBlank(custName)) {
            return CollUtil.newArrayList();
        }
        CommonCustQuery commonCustQuery = new CommonCustQuery();
        commonCustQuery.setCustName(custName);
        Object bodyBusi = getBodyBusi(commonCustQuery, "MGCU0043");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0043OutputbodyBusi mgcu0043OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0043OutputbodyBusi.class);
        List<PersCustInfoDetail> persCustInfoDetailList = mgcu0043OutputbodyBusi.getPersCustInfoDetailList();
        return CollUtil.isEmpty(persCustInfoDetailList) ? CollUtil.newArrayList() : persCustInfoDetailList;
    }

    @Override
    public CustomerLoanCreditDTO findCustConferInfo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNo(custNo, "MGCU0044");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0044OutputbodyBusi mgcu0044OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0044OutputbodyBusi.class);
        return mgcu0044OutputbodyBusi.getCustomerLoanCreditDTO();
    }

    @Override
    public CustomerLoanCreditDTO updateConfer(Date latestReptDt, String orgNo, String custNo, String operrNo,
                                              BigDecimal dfltProb, String interRatingLvl) {
        MGCU0045InputbodyBusi mgcu0045InputbodyBusi = new MGCU0045InputbodyBusi();
        mgcu0045InputbodyBusi.setLatestReptDt(latestReptDt);
        mgcu0045InputbodyBusi.setOrgNo(orgNo);
        mgcu0045InputbodyBusi.setCustNo(custNo);
        mgcu0045InputbodyBusi.setOperrNo(operrNo);
        mgcu0045InputbodyBusi.setDfltProb(dfltProb);
        mgcu0045InputbodyBusi.setInterRatingLvl(interRatingLvl);
        mgcu0045InputbodyBusi.setChnlNo(CHNL_NO);
        Object bodyBusi = getBodyBusi(getResult(custFeignService.updateConfer(mgcu0045InputbodyBusi)));
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0045OutputbodyBusi mgcu0045OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0045OutputbodyBusi.class);
        return mgcu0045OutputbodyBusi.getCustomerLoanCreditDTO();
    }

    @Override
    public List<BsgSysCustinfoResultDTO> dataMissingQuery(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return CollUtil.newArrayList();
        }
        Object bodyBusi = getBodyBusiByCustNo(custNo, "MGCU0047");
        if (Objects.isNull(bodyBusi)) {
            return CollUtil.newArrayList();
        }
        MGCU0047OutputbodyBusi mgcu0047OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0047OutputbodyBusi.class);
        List<BsgSysCustinfoResultDTO> bsgSysCustinfoResultDtos = mgcu0047OutputbodyBusi.getBsgSysCustinfoResultDTOS();
        return CollUtil.isEmpty(bsgSysCustinfoResultDtos) ? CollUtil.newArrayList() : bsgSysCustinfoResultDtos;
    }

    @Override
    public boolean isUndesirableCustomer(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return false;
        }
        Object bodyBusi = getBodyBusiByCustNo(custNo, "MGCU0048");
        if (Objects.isNull(bodyBusi)) {
            return false;
        }
        MGCU0048OutputbodyBusi mgcu0048OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0048OutputbodyBusi.class);
        return StrUtil.equals(CommonConstant.CHAR_ONE, mgcu0048OutputbodyBusi.getNpCustFlag());
    }

    @Override
    public BsgDataComparison findDataComparison(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNo(custNo, "MGCU0051");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0051OutputbodyBusi mgcu0051OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0051OutputbodyBusi.class);
        return mgcu0051OutputbodyBusi.getBsgDataComparison();
    }

    @Override
    public List<CorpRelateInfo> findCompanyCustRelationInfoByRelaSubType(String custNo, String relaSubType) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        Object bodyBusi = getBodyBusiByCustNoAndRelaSubType(custNo, relaSubType, "MGCU0055");
        if (Objects.isNull(bodyBusi)) {
            return null;
        }
        MGCU0055OutputbodyBusi mgcu0055OutputbodyBusi = JSON
                .parseObject(JSON.toJSONString(bodyBusi), MGCU0055OutputbodyBusi.class);
        List<CorpRelateInfo> corpRelateInfoList = mgcu0055OutputbodyBusi.getCorpRelateInfoList();
        return CollUtil.isEmpty(corpRelateInfoList) ? CollUtil.newArrayList() : corpRelateInfoList;
    }

    @Override
    @Cacheable(cacheManager = "custTypeCache", value = "custType", key = "#custNo", condition = "#custNo!=null", sync = true)
    public String findCustType(String custNo) {
        MGCU0034OutputbodyBusi mgcu0034OutputbodyBusi = findMgcu0034OutputbodyBusi(custNo);
        return Objects.isNull(mgcu0034OutputbodyBusi) ? null : mgcu0034OutputbodyBusi.getCustOriType();
    }

    @Override
    public boolean isCompanyCust(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        return CustTypeEnum.isCompanyCust(custService.findCustType(custNo));
    }

    @Override
    public boolean isInterbankCust(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        return CustTypeEnum.isInterbankCust(custService.findCustType(custNo));
    }

    @Override
    public boolean isPersonalCust(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        return CustTypeEnum.isPersonalCust(custService.findCustType(custNo));
    }

    @Override
    public String findCoarseGrainedCustType(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        CustTypeEnum custTypeEnum = CustTypeEnum.getByCustType(custService.findCustType(custNo));
        if (Objects.isNull(custTypeEnum)) {
            return null;
        }
        return custTypeEnum.getCoarseGrainedCustType();
    }

    @Override
    public List<AddressInfo> findCustAddressInfo(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (Objects.nonNull(CustTypeEnum.getByCustType(custType))) {
            return findCustAddressInfo(custNo, custType);
        }
        return CollUtil.newArrayList();
    }

    @Override
    public List<CustFlagInfo> findCustFlagInfoWithoutCustType(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (Objects.nonNull(CustTypeEnum.getByCustType(custType))) {
            return findCustFlagInfo(custNo, custType, cdNos);
        }
        return CollUtil.newArrayList();
    }

    @Override
    public List<CustFlagInfo> findCompanyCustFlagInfo(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (CustTypeEnum.isCompanyCust(custType)) {
            return findCustFlagInfo(custNo, custType, cdNos);
        }
        return CollUtil.newArrayList();
    }

    @Override
    public List<CustFlagInfo> findPersonalCustFlagInfo(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (CustTypeEnum.isPersonalCust(custType)) {
            return findCustFlagInfo(custNo, custType, cdNos);
        }
        return CollUtil.newArrayList();
    }

    @Override
    public Map<String, String> findCustFlagInfoToMap(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (Objects.nonNull(CustTypeEnum.getByCustType(custType))) {
            return findCustFlagInfoToMap(custNo, custType, cdNos);
        }
        return MapUtil.newHashMap();
    }

    @Override
    public Map<String, String> findCompanyCustFlagInfoToMap(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (CustTypeEnum.isCompanyCust(custType)) {
            return findCustFlagInfoToMap(custNo, custType, cdNos);
        }
        return MapUtil.newHashMap();
    }

    @Override
    public Map<String, String> findPersonalCustFlagInfoToMap(String custNo, String... cdNos) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (CustTypeEnum.isPersonalCust(custType)) {
            return findCustFlagInfoToMap(custNo, custType, cdNos);
        }
        return MapUtil.newHashMap();
    }

    private Map<String, String> findCustFlagInfoToMap(String custNo, String custType, String... cdNos) {
        return findCustFlagInfo(custNo, custType, cdNos).stream()
                .collect(Collectors.toMap(CustFlagInfo::getCdNo, CustFlagInfo::getCdVal));
    }

    @Override
    public List<CustFlagInfo> cudCustFlagInfo(String operNo, String custNo, List<CustFlagInfo> custFlagInfoList) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        return cudCustFlagInfo(custFlagInfoList, operNo, custNo, custService.findCustType(custNo));
    }

    @Override
    public List<CustFlagInfo> cudCustFlagInfo(String operNo, String areaCode, String custNo,
                                              List<CustFlagInfo> custFlagInfoList) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        return cudCustFlagInfo(operNo, areaCode, custNo, custService.findCustType(custNo), custFlagInfoList);
    }

    @Override
    public List<CustFlagInfo> cudCustFlagInfo(List<CustFlagInfo> custFlagInfoList, String operNo, String custNo,
                                              String custType) {
        OperBaseInfoDTO operBaseInfoDto = operService.findOperByOperNo(operNo);
        if (Objects.isNull(operBaseInfoDto)) {
            return CollUtil.newArrayList();
        }
        return cudCustFlagInfo(operNo, operBaseInfoDto.getAreaCode(), custNo, custType, custFlagInfoList);
    }

    @Override
    public List<CustContactInfo> findCustContactInfo(String custNo) {
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (Objects.nonNull(CustTypeEnum.getByCustType(custType))) {
            return findCustContactInfo(custNo, custType);
        }
        return CollUtil.newArrayList();
    }

    @Override
    public String findCustPhoneNumber(String custNo) {
        List<CustContactInfo> custContactInfos = findCustContactInfo(custNo);
        if (CollUtil.isEmpty(custContactInfos)) {
            return null;
        }
        return custContactInfos.stream()
                .filter(custContactInfo -> StrUtil.equals(CommonConstant.CHAR_ONE, custContactInfo.getDfltInd()))
                .map(CustContactInfo::getContNo).filter(PhoneUtil::isMobile).findAny().orElse(null);
    }

    @Override
    public CorpCertInfo findCompanyCustCertificateInfoByCertType(String custNo, String certType) {
        return findCompanyCustCertificateInfo(custNo).stream()
                .filter(corpCertInfo -> StrUtil.equals(corpCertInfo.getCertType(), certType)).findFirst()
                .orElse(null);
    }

    @Override
    public PersCertInfo findPersonalCustCertificateInfoByCertType(String custNo, String certType) {
        return findPersonalCustCertificateInfo(custNo).stream()
                .filter(persCertInfo -> StrUtil.equals(persCertInfo.getCertType(), certType)).findFirst()
                .orElse(null);
    }

    @Override
    public List<CorpRelateInfo> findCompanyCustShareholderRelationInfo(String custNo) {
        return findCompanyCustRelationInfo(custNo).stream()
                .filter(corpRelateInfo -> StrUtil.isNotBlank(corpRelateInfo.getRelaType()))
                .filter(corpRelateInfo -> RelaSubTypeEnum.isShareholder(corpRelateInfo.getRelaType()))
                .filter(corpRelateInfo -> StrUtil.isNotBlank(corpRelateInfo.getRelaSubType()))
                .collect(Collectors.toList());
    }

    @Override
    public List<CorpRelateInfo> findCompanyCustSeniorManagerRelationInfo(String custNo) {
        return findCompanyCustRelationInfo(custNo).stream()
                .filter(corpRelateInfo -> StrUtil.isNotBlank(corpRelateInfo.getRelaType()))
                .filter(corpRelateInfo -> RelaSubTypeEnum.isSeniorManager(corpRelateInfo.getRelaType()))
                .filter(corpRelateInfo -> StrUtil.isNotBlank(corpRelateInfo.getRelaSubType()))
                .collect(Collectors.toList());
    }

    @Override
    public boolean checkBlack(String custName, String certType, String certNo) {
        if (StrUtil.isBlank(custName) || StrUtil.isBlank(certType) || StrUtil.isBlank(certNo)) {
            return false;
        }
        BlacklistQueryPerInputDetail blacklistQueryPerInputDetail = new BlacklistQueryPerInputDetail();
        blacklistQueryPerInputDetail.setCustName(custName);
        blacklistQueryPerInputDetail.setCertType(certType);
        blacklistQueryPerInputDetail.setCertNo(certNo);
        MGCU0020InputbodyBusi mgcu0020InputbodyBusi = new MGCU0020InputbodyBusi();
        mgcu0020InputbodyBusi.setBlacklistQueryPerInputDetail(blacklistQueryPerInputDetail);
        MGCU0020OutputbodyBusi mgcu0020OutputbodyBusi = checkBlack(mgcu0020InputbodyBusi);
        if (Objects.isNull(mgcu0020OutputbodyBusi)) {
            return false;
        }
        List<BlackNamePers> blackNamePersList = mgcu0020OutputbodyBusi.getPersBlackName();
        if (CollUtil.isEmpty(blackNamePersList)) {
            return false;
        }
        return blackNamePersList.stream().map(BlackNamePers::getMedBlaCnt).filter(Objects::nonNull)
                .map(medBlaCnt -> medBlaCnt > 0).findAny().orElse(false);
    }

    @Override
    public Map<String, Boolean> checkBlack(String type, String... custNames) {
        if (ArrayUtil.isEmpty(custNames)) {
            return MapUtil.newHashMap();
        }
        String usedType = StrUtil.isBlank(type) ? CommonConstant.CHAR_TWO : type;
        List<BlacklistQueryCorpInputDetail> blacklistQueryCorpInputDetailList = Stream.of(custNames).map(custName -> {
            BlacklistQueryCorpInputDetail blacklistQueryCorpInputDetail = new BlacklistQueryCorpInputDetail();
            blacklistQueryCorpInputDetail.setType(usedType);
            blacklistQueryCorpInputDetail.setCustName(custName);
            return blacklistQueryCorpInputDetail;
        }).collect(Collectors.toList());
        MGCU0020InputbodyBusi mgcu0020InputbodyBusi = new MGCU0020InputbodyBusi();
        mgcu0020InputbodyBusi.setCorpInput(blacklistQueryCorpInputDetailList);
        MGCU0020OutputbodyBusi mgcu0020OutputbodyBusi = checkBlack(mgcu0020InputbodyBusi);
        if (Objects.isNull(mgcu0020OutputbodyBusi)) {
            return MapUtil.newHashMap();
        }
        List<BatchCorpBlackName> batchCorpBlackNameList = mgcu0020OutputbodyBusi.getCorpBatchBlackName();
        if (CollUtil.isEmpty(batchCorpBlackNameList)) {
            return MapUtil.newHashMap();
        }
        return batchCorpBlackNameList.stream().collect(Collectors.toMap(
                BatchCorpBlackName::getCustName,
                batchCorpBlackName -> StrUtil.isNotBlank(batchCorpBlackName.getMedBlaFlag())
        ));
    }

    @Override
    public String createCustInfo(String operNo, CustomerIdNoTypeNameDTO customerIdNoTypeNameDto) {
        OperBaseInfoDTO operBaseInfoDto = operService.findOperByOperNo(operNo);
        if (Objects.isNull(operBaseInfoDto)) {
            return null;
        }
        return createCustInfo(operNo, operBaseInfoDto.getAreaCode(), operBaseInfoDto.getNodeNo(), customerIdNoTypeNameDto);
    }

    @Override
    public boolean isCustExist(String custNo) {
        boolean flag = false;
        CustService custService = SpringContextUtils.getBean(CustService.class);
        String custType = custService.findCustType(custNo);
        if (CustTypeEnum.isCompanyCust(custType)) {
            CorpBaseInfo corpBaseInfo = findCompanyCustBaseInfo(custNo);
            if (Objects.nonNull(corpBaseInfo)) {
                flag = true;
            }
        } else if (CustTypeEnum.isPersonalCust(custType)) {
            PersBaseInfo persBaseInfo = findPersonalCustBaseInfo(custNo);
            if (Objects.nonNull(persBaseInfo)) {
                flag = true;
            }
        }
        return flag;
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "custName", key = "#custNo", condition = "#custNo!=null", sync = true)
    public String findCustNameByCustNo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return null;
        }
        return getResult(custFeignService.findCustNameByCustNo(custNo));
    }

}