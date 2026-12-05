package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface NodeAreaRelaService {

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    List<NodeBaseInfoDTO> findNodesByAreaCode(String areaCode);

    /**
     * 根据机构号查询网点信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    NodeAreaDTO findNodeAreaByNodeNo(String nodeNo);

}

