package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.NodeFeignService;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.service.common.persistent.NodeService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "nodeService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NodeServiceImpl implements NodeService {

    private final NodeFeignService nodeFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    private Boolean getBooleanResult(ResultObject<Boolean> resultObject) {
        if (resultObject.isFail() || Objects.isNull(resultObject.getResult())) {
            return Boolean.FALSE;
        }
        return resultObject.getResult();
    }

    @Override
    @Cacheable(cacheManager = "nodeBaseInfoCache", value = "nodeBaseInfo", key = "#nodeNo", condition = "#nodeNo!=null", sync = true)
    public NodeBaseInfoDTO findNodeByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findNodeByNodeNo(nodeNo));
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "nodeName", key = "#nodeNo", condition = "#nodeNo!=null", sync = true)
    public String findNodeNameByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findNodeNameByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findFirstBankByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFirstBankByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findFirstBankAreaByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFirstBankAreaByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findDirectSaleByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findDirectSaleByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findHeadFirstLevelNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findHeadFirstLevelNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findSuperiorOrgan(String nodeNo) {
        return getResult(nodeFeignService.findSuperiorOrgan(nodeNo, CommonConstant.CHAR_ZERO));
    }

    @Override
    public NodeBaseInfoDTO findSuperiorOrgan(String nodeNo, String priority) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findSuperiorOrgan(nodeNo, priority));
    }

    @Override
    public NodeBaseInfoDTO findFirstBankOrFirstBankAreaByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFirstBankOrFirstBankAreaByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findBankAreaOrFirstBankByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findBankAreaOrFirstBankByNodeNo(nodeNo));
    }

    @Override
    public String findFirstBankOrJurisdictionByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFirstBankOrJurisdictionByNodeNo(nodeNo));
    }

    @Override
    public List<NodeBaseInfoDTO> findChildTeamsByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findChildTeamsByNodeNo(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    @Cacheable(cacheManager = "fatherNodeBaseInfoCache", value = "fatherNodeBaseInfo", key = "#nodeNo", condition = "#nodeNo!=null", sync = true)
    public NodeBaseInfoDTO findFatherNode(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFatherNode(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findBranchByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findBranchByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findFatherSubbranchByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findFatherSubbranchByNodeNo(nodeNo));
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "nodeTypeName", key = "#nodeType", condition = "#nodeType!=null", sync = true)
    public String findNodeTypeName(String nodeType) {
        if (StrUtil.isBlank(nodeType)) {
            return null;
        }
        return getResult(nodeFeignService.findNodeTypeName(nodeType));
    }

    @Override
    public List<NodeBaseInfoDTO> findSubbranchByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findSubbranchByNodeNo(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public Boolean isParentRelation(String childNo, String fatherNo) {
        if (StrUtil.isBlank(childNo) || StrUtil.isBlank(fatherNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isParentRelation(childNo, fatherNo));
    }

    @Override
    public Boolean isNodeOfHeadOffice(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isNodeOfHeadOffice(nodeNo));
    }

    @Override
    public Boolean isBranch(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isBranch(nodeNo));
    }

    @Override
    public Boolean isSubbranch(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isSubbranch(nodeNo));
    }

    @Override
    public Boolean isAreaBank(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isAreaBank(nodeNo));
    }

    @Override
    public Boolean isDirectSale(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isDirectSale(nodeNo));
    }

    @Override
    public Boolean isTeam(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return Boolean.FALSE;
        }
        return getBooleanResult(nodeFeignService.isTeam(nodeNo));
    }

    @Override
    public List<String> findChildrenNodes(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<String> result = getResult(nodeFeignService.findChildrenNodes(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<NodeBaseInfoDTO> findChildrenNode(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findChildrenNode(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<String> findChildrenNodesByNodeNos(List<String> nodeNos) {
        if (CollUtil.isEmpty(nodeNos)) {
            return CollUtil.newArrayList();
        }
        List<String> result = getResult(nodeFeignService.findChildrenNodesByNodeNos(nodeNos));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<NodeBaseInfoDTO> findAllBusinessTeamsInAuth(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findAllBusinessTeamsInAuth(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<NodeBaseInfoDTO> findAllBranches() {
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findAllBranches());
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<NodeBaseInfoDTO> findSaleTeamsByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.findSaleTeamsByNodeNo(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public NodeBaseInfoDTO findCompSaleTeamByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findCompSaleTeamByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findSmallCompSaleTeamByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findSmallCompSaleTeamByNodeNo(nodeNo));
    }

    @Override
    public NodeBaseInfoDTO findRetailTeamByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeFeignService.findRetailTeamByNodeNo(nodeNo));
    }

    @Override
    public List<NodeBaseInfoDTO> getNextStepNodes(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeFeignService.getNextStepNodes(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

}
