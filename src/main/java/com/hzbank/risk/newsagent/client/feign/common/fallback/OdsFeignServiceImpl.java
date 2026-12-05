package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.OdsFeignService;
import com.hzbank.risk.newsagent.client.forest.common.OdsClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;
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
public class OdsFeignServiceImpl implements FallbackFactory<OdsFeignService> {

    private final OdsClient odsClient;

    private final static String SYSTEM = "公共模块（抽数）";

    @Override
    public OdsFeignService create(Throwable cause) {
        log.error("OdsFeign接口异常！", cause);
        return new OdsFeignService() {
            @Override
            public ResultObject<OdsOutputDTO> handOut(RequestInfoBodyDTO requestInfoBodyDto) {
                ResultObject<OdsOutputDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        odsClient.handOut(requestInfoBodyDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
