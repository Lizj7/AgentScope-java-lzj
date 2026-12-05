package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.PostFeignService;
import com.hzbank.risk.newsagent.client.forest.common.PostClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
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
public class PostFeignServiceImpl implements FallbackFactory<PostFeignService> {

    private final PostClient postClient;

    private final static String SYSTEM = "公共模块（岗位）";

    @Override
    public PostFeignService create(Throwable cause) {
        log.error("PostFeign接口异常！", cause);
        return new PostFeignService() {
            @Override
            public ResultObject<String> findPosNameByAppCode(String appPosCode) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        postClient.findPosNameByAppCode(appPosCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findPosNameByBaseCode(String basePosCode) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        postClient.findPosNameByBaseCode(basePosCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}

