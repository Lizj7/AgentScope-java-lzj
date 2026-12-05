package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.NodeAreaRelaService;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class NodeAreaRelaUtils {

    private static NodeAreaRelaService nodeAreaRelaService;

    private NodeAreaRelaUtils() {
    }

    public static void setNodeAreaRelaService(NodeAreaRelaService nodeAreaRelaService) {
        NodeAreaRelaUtils.nodeAreaRelaService = nodeAreaRelaService;
    }

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findNodesByAreaCode(String areaCode) {
        return nodeAreaRelaService.findNodesByAreaCode(areaCode);
    }

    /**
     * 根据机构号查询网点信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeAreaDTO findNodeAreaByNodeNo(String nodeNo) {
        return nodeAreaRelaService.findNodeAreaByNodeNo(nodeNo);
    }

}

