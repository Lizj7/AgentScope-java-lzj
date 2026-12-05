package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.CoreFeignService;
import com.hzbank.risk.newsagent.client.forest.common.CoreClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CoreFeignServiceImpl implements FallbackFactory<CoreFeignService> {

    private final CoreClient coreClient;

    private final static String SYSTEM = "公共模块（核心）";

    @Override
    public CoreFeignService create(Throwable cause) {
        log.error("CoreFeign接口异常！", cause);
        return new CoreFeignService() {
            @Override
            public ResultObject<BigDecimal> queryExchgQry(String curType, String date) {
                ResultObject<BigDecimal> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        coreClient.queryExchgQry(curType, date), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<LinkedHashMap<String, String>> queryHolidayMap(String startDt, String endDt) {
                ResultObject<LinkedHashMap<String, String>> resultObject = ErrorMessageUtils
                        .getResultFromForestResponse(coreClient.queryHolidayMap(startDt, endDt), SYSTEM);
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Integer> queryHolidayCount(String startDt, String endDt) {
                ResultObject<Integer> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        coreClient.queryHolidayCount(startDt, endDt), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<LinkedHashMap<String, String>> queryWorkdayMap(String startDt, String endDt) {
                ResultObject<LinkedHashMap<String, String>> resultObject = ErrorMessageUtils
                        .getResultFromForestResponse(coreClient.queryWorkdayMap(startDt, endDt), SYSTEM);
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Integer> queryWorkdayCount(String startDt, String endDt) {
                ResultObject<Integer> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        coreClient.queryWorkdayCount(startDt, endDt), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
