package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.NodeFeignService;
import com.hzbank.risk.newsagent.client.forest.common.NodeClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OrgnzationTreeDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.TreeDTO;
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
public class NodeFeignServiceImpl implements FallbackFactory<NodeFeignService> {

    private final NodeClient nodeClient;

    private final static String SYSTEM = "公共模块（机构）";

    @Override
    public NodeFeignService create(Throwable cause) {
        log.error("NodeFeign接口异常！", cause);
        return new NodeFeignService() {
            @Override
            public ResultObject<List<TreeDTO>> findOrgnzationTree(OrgnzationTreeDTO orgnzationTreeDto) {
                ResultObject<List<TreeDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findOrgnzationTree(orgnzationTreeDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeInfoDTO> findNodeTreeByNodeNo(String nodeNo) {
                ResultObject<NodeInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findNodeTreeByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findNodeByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findNodeByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findNodeNameByNodeNo(String nodeNo) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findNodeNameByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findFirstBankByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFirstBankByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findFirstBankAreaByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFirstBankAreaByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findDirectSaleByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findDirectSaleByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findHeadFirstLevelNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findHeadFirstLevelNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findSuperiorOrgan(String nodeNo, String priority) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findSuperiorOrgan(nodeNo, priority), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findFirstBankOrFirstBankAreaByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFirstBankOrFirstBankAreaByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findBankAreaOrFirstBankByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findBankAreaOrFirstBankByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findFirstBankOrJurisdictionByNodeNo(String nodeNo) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFirstBankOrJurisdictionByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findChildTeamsByNodeNo(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findChildTeamsByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findFatherNode(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFatherNode(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findBranchByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findBranchByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findFatherSubbranchByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findFatherSubbranchByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> findNodeTypeName(String nodeType) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findNodeTypeName(nodeType), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findSubbranchByNodeNo(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findSubbranchByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isParentRelation(String childNo, String fatherNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isParentRelation(childNo, fatherNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isNodeOfHeadOffice(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isNodeOfHeadOffice(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isBranch(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isBranch(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isSubbranch(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isSubbranch(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isAreaBank(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isAreaBank(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isDirectSale(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isDirectSale(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> isTeam(String nodeNo) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.isTeam(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<String>> findChildrenNodes(String nodeNo) {
                ResultObject<List<String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findChildrenNodes(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findChildrenNode(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findChildrenNode(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<String>> findChildrenNodesByNodeNos(List<String> nodeNos) {
                ResultObject<List<String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findChildrenNodesByNodeNos(nodeNos), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findAllBusinessTeamsInAuth(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findAllBusinessTeamsInAuth(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findAllBranches() {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findAllBranches(), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> findSaleTeamsByNodeNo(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findSaleTeamsByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findCompSaleTeamByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findCompSaleTeamByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findSmallCompSaleTeamByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findSmallCompSaleTeamByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<NodeBaseInfoDTO> findRetailTeamByNodeNo(String nodeNo) {
                ResultObject<NodeBaseInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.findRetailTeamByNodeNo(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeBaseInfoDTO>> getNextStepNodes(String nodeNo) {
                ResultObject<List<NodeBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        nodeClient.getNextStepNodes(nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
