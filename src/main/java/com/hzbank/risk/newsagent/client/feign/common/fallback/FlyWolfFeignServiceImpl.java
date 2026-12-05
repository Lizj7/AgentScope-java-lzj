package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.FlyWolfFeignService;
import com.hzbank.risk.newsagent.client.forest.common.FlyWolfClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.FlyWolfOperDTO;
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
public class FlyWolfFeignServiceImpl implements FallbackFactory<FlyWolfFeignService> {

    private final FlyWolfClient flyWolfClient;

    private final static String SYSTEM = "公共模块（飞狼接口）";

    @Override
    public FlyWolfFeignService create(Throwable cause) {
        log.error("FlyWolfFeign接口异常！", cause);
        return new FlyWolfFeignService() {
            @Override
            public ResultObject<String> sendMessage(String receiveIds, String content) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        flyWolfClient.sendMessage(receiveIds, content), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<FlyWolfOperDTO>> getByOperName(String operName) {
                ResultObject<List<FlyWolfOperDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        flyWolfClient.getByOperName(operName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
