package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.NodeAreaService;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class NodeAreaUtils {

    private static NodeAreaService nodeAreaService;

    private NodeAreaUtils() {
    }

    public static void setNodeAreaService(NodeAreaService nodeAreaService) {
        NodeAreaUtils.nodeAreaService = nodeAreaService;
    }

    /**
     * 根据网点编号获取核算网点
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    public static NodeAreaDTO findNodeByAreaCode(String areaCode) {
        return nodeAreaService.findNodeByAreaCode(areaCode);
    }

    /**
     * 根据网点编号获取网点名称
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    public static String findAreaNameByCode(String areaCode) {
        return nodeAreaService.findAreaNameByCode(areaCode);
    }

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findNodesByAreaCode(String areaCode) {
        return nodeAreaService.findNodesByAreaCode(areaCode);
    }

}

