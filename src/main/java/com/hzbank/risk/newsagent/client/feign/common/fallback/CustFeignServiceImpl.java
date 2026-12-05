package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.ecif.eccu.microservice.param.MGCU0006.MGCU0006InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0007.MGCU0007InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0020.MGCU0020InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0021.MGCU0021InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.MGCU0045.MGCU0045InputbodyBusi;
import com.hzbank.ecif.eccu.microservice.param.common.CommonCustQuery;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.client.feign.common.CustFeignService;
import com.hzbank.risk.newsagent.client.forest.common.CustClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSimpleDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustFeignServiceImpl implements FallbackFactory<CustFeignService> {

    private final CustClient custClient;

    private final static String SYSTEM = "公共模块（客户接口）";

    @Override
    public CustFeignService create(Throwable cause) {
        log.error("CustFeign接口异常！", cause);
        return new CustFeignService() {

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustDto(CommonCustQuery commonCustQuery,
                                                                    String custInterface) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustDto(commonCustQuery, custInterface), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNo(String custNo, String custInterface) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNo(custNo, custInterface), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNo(CustSimpleDTO custSimpleDto) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNo(custSimpleDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndType(String custNo, String custType,
                                                                          String custInterface) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndType(custNo, custType, custInterface), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndCustType(CustSimpleDTO custSimpleDto) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndCustType(custSimpleDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndTransCd(String custNo, String transCd,
                                                                             String custInterface) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndTransCd(custNo, transCd, custInterface), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndTransCd(CustSimpleDTO custSimpleDto) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndTransCd(custSimpleDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndRelaSubType(String custNo, String relaSubType,
                                                                                 String custInterface) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndRelaSubType(custNo, relaSubType, custInterface), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustInfoByCustNoAndRelaSubType(CustSimpleDTO custSimpleDto) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustInfoByCustNoAndRelaSubType(custSimpleDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> findCustFlagInfo(MGCU0006InputbodyBusi mgcu0006InputbodyBusi) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustFlagInfo(mgcu0006InputbodyBusi), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> cudCustFlagInfo(MGCU0007InputbodyBusi mgcu0007InputbodyBusi,
                                                              String operNo, String areaCode) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.cudCustFlagInfo(mgcu0007InputbodyBusi, operNo, areaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> checkBlack(MGCU0020InputbodyBusi mgcu0020InputbodyBusi) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.checkBlack(mgcu0020InputbodyBusi), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> createCustInfo(MGCU0021InputbodyBusi mgcu0021InputbodyBusi,
                                                             String operNo, String areaCode) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.createCustInfo(mgcu0021InputbodyBusi, operNo, areaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<HeagleOutput> updateConfer(MGCU0045InputbodyBusi mgcu0045InputbodyBusi) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.updateConfer(mgcu0045InputbodyBusi), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findCustNameByCustNo(String custNo) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custClient.findCustNameByCustNo(custNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
