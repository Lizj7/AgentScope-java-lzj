package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.SortFeignService;
import com.hzbank.risk.newsagent.client.forest.common.SortClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class SortFeignServiceImpl implements FallbackFactory<SortFeignService> {

    private final SortClient sortClient;

    private final static String SYSTEM = "公共模块（字典表）";

    @Override
    public SortFeignService create(Throwable cause) {
        log.error("SortFeign接口异常！", cause);
        return new SortFeignService() {
            @Override
            public ResultObject<SelectDTO> findSelectByCacheName(String appName, String topSort, String sortNo) {
                ResultObject<SelectDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        sortClient.findSelectByCacheName(appName, topSort, sortNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<SelectDTO>> findSelectListByCacheName(String appName, String topSort) {
                ResultObject<List<SelectDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        sortClient.findSelectListByCacheName(appName, topSort), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<SelectDTO>> getSingleCascadeSelect(String appName, String topSort, String fatherSort) {
                ResultObject<List<SelectDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        sortClient.getSingleCascadeSelect(appName, topSort, fatherSort), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<SelectDTO>> getMultipleCascadeSelect(String appName, String topSort, String fatherSort, String childrenTopSort) {
                ResultObject<List<SelectDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        sortClient.getMultipleCascadeSelect(appName, topSort, fatherSort, childrenTopSort), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
