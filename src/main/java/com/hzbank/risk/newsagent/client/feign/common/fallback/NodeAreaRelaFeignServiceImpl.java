package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.NodeAreaRelaFeignService;
import com.hzbank.risk.newsagent.client.forest.common.NodeAreaRelaClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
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
public class NodeAreaRelaFeignServiceImpl implements FallbackFactory<NodeAreaRelaFeignService> {

    private final NodeAreaRelaClient nodeAreaRelaClient;

    private final static String SYSTEM = "公共模块（NodeAreaRelaFeign）";

    @Override
    public NodeAreaRelaFeignService create(Throwable cause) {
        log.error("NodeAreaRelaFeign接口异常！", cause);
        return new NodeAreaRelaFeignService() {
            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findNodesByAreaCode(String areaCode) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeAreaRelaClient.findNodesByAreaCode(areaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeAreaDTO> findNodeAreaByNodeNo(String nodeNo) {
                ResultObject<NodeAreaDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeAreaRelaClient.findNodeAreaByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
