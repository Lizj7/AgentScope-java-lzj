package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.NodeAreaFeignServiceImpl;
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
@FeignClient(contextId = "nodeAreaFeignService", value = "micro-risk-auth-check", fallbackFactory = NodeAreaFeignServiceImpl.class)
public interface NodeAreaFeignService {

    /**
     * 根据网点编号获取核算网点
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @GetMapping("/nodeArea/findNodeByAreaCode")
    @ResponseBody
    ResultObject<NodeAreaDTO> findNodeByAreaCode(@RequestParam("areaCode") String areaCode);

    /**
     * 根据网点编号获取网点名称
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @GetMapping("/nodeArea/findAreaNameByCode")
    @ResponseBody
    ResultObject<String> findAreaNameByCode(@RequestParam("areaCode") String areaCode);

    /**
     * 根据网点号查找与该网点关联的所有机构
     *
     * @param areaCode 网点编号
     * @return 返回
     */
    @GetMapping("/nodeAreaRela/findNodesByAreaCode")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findNodesByAreaCode(@RequestParam("areaCode") String areaCode);

}

