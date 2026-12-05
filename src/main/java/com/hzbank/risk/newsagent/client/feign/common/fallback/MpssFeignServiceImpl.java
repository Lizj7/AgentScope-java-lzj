package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.client.feign.common.MpssFeignService;
import com.hzbank.risk.newsagent.client.forest.common.MpssClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;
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
public class MpssFeignServiceImpl implements FallbackFactory<MpssFeignService> {

    private final MpssClient mpssClient;

    private final static String SYSTEM = "公共模块（消息）";

    @Override
    public MpssFeignService create(Throwable cause) {
        log.error("MpssFeign接口异常！", cause);
        return new MpssFeignService() {
            @Override
            public ResultObject<HeagleOutput> createMsg(List<MsgInfoInputDetail> msgInfoInputDetailList) {
                ResultObject<HeagleOutput> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        mpssClient.createMsg(msgInfoInputDetailList), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
