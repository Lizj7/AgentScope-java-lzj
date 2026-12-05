package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.CipherFeignService;
import com.hzbank.risk.newsagent.client.forest.common.CipherClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;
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
public class ChipherFeignServiceImpl implements FallbackFactory<CipherFeignService> {

    private final CipherClient cipherClient;

    private final static String SYSTEM = "公共模块（密码）";

    @Override
    public CipherFeignService create(Throwable cause) {
        log.error("CipherFeign接口异常！", cause);
        return new CipherFeignService() {

            @Override
            public ResultObject<String> generateMac(MacDTO macDto) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        cipherClient.generateMac(macDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> verifyMac(MacDTO macDto) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        cipherClient.verifyMac(macDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
