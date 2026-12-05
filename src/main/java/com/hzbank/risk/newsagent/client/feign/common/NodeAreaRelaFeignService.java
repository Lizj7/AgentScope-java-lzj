package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.NodeAreaRelaFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "nodeAreaRelaFeignService", value = "micro-risk-auth-check", fallbackFactory = NodeAreaRelaFeignServiceImpl.class)
public interface NodeAreaRelaFeignService {

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @GetMapping("/nodeAreaRela/findNodesByAreaCode")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findNodesByAreaCode(@RequestParam("areaCode") String areaCode);

    /**
     * 根据机构号查询网点信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/nodeAreaRela/findAreaByNodeNo")
    @ResponseBody
    ResultObject<NodeAreaDTO> findNodeAreaByNodeNo(@RequestParam("nodeNo") String nodeNo);

}

