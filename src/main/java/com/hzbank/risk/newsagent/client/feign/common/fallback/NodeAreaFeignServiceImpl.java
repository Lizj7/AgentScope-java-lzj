package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.NodeAreaFeignService;
import com.hzbank.risk.newsagent.client.forest.common.NodeAreaClient;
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
public class NodeAreaFeignServiceImpl implements FallbackFactory<NodeAreaFeignService> {

    private final NodeAreaClient nodeAreaClient;

    private final static String SYSTEM = "公共模块（网点）";

    @Override
    public NodeAreaFeignService create(Throwable cause) {
        log.error("NodeAreaFeign接口异常！", cause);
        return new NodeAreaFeignService() {
            @Override
            public ResultObject<NodeAreaDTO> findNodeByAreaCode(String findNodeByAreaCode) {
                ResultObject<NodeAreaDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeAreaClient.findNodeByAreaCode(findNodeByAreaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findAreaNameByCode(String areaCode) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeAreaClient.findAreaNameByCode(areaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findNodesByAreaCode(String areaCode) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeAreaClient.findNodesByAreaCode(areaCode), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
