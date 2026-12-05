package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.OperFeignService;
import com.hzbank.risk.newsagent.client.forest.common.OperClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoOperatorDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodePostDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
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
public class OperFeignServiceImpl implements FallbackFactory<OperFeignService> {

    private final OperClient operClient;

    private final static String SYSTEM = "公共模块（操作员）";

    @Override
    public OperFeignService create(Throwable cause) {
        log.error("OperFeign接口异常！", cause);
        return new OperFeignService() {
            @Override
            public ResultObject<OperBaseInfoDTO> findOperByOperNo(String operNo) {
                ResultObject<OperBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperByOperNo(operNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<OperBaseInfoDTO>> findOperByOperNos(List<String> operNos) {
                ResultObject<List<OperBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperByOperNos(operNos), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findOperNameByOperNo(String operNo) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperNameByOperNo(operNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.success(operNo);
            }

            @Override
            public ResultObject<List<String>> findAppPosCodeByOperNo(String operNo) {
                ResultObject<List<String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findAppPosCodeByOperNo(operNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<String>> findOperatorNoByAppPosCode(String appPosCode, String nodeNo) {
                ResultObject<List<String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperatorNoByAppPosCode(appPosCode, nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<OperBaseInfoDTO>> findOperByNodeNo(String nodeNo) {
                ResultObject<List<OperBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<BsgSsoOperatorDTO>> findOperatorsByNodeNoAndBasePos(NodePostDTO nodePostDto) {
                ResultObject<List<BsgSsoOperatorDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperatorsByNodeNoAndBasePos(nodePostDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<BsgSsoOperatorDTO>> findOperatorsByNodeNoAndAppPos(NodePostDTO nodePostDto) {
                ResultObject<List<BsgSsoOperatorDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        operClient.findOperatorsByNodeNoAndAppPos(nodePostDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
