package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.SortFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "sortFeignService", value = "micro-risk-auth-check", fallbackFactory = SortFeignServiceImpl.class)
public interface SortFeignService {

    /**
     * 参数分类序号和参数序号--获取字典对象
     *
     * @param appName 服务名
     * @param topSort 字典名称
     * @param sortNo  字典项名称
     * @return 返回
     */
    @GetMapping("/sort/findSelectByCacheName")
    @ResponseBody
    ResultObject<SelectDTO> findSelectByCacheName(@RequestParam("appName") String appName,
                                                  @RequestParam("topSort") String topSort,
                                                  @RequestParam("sortNo") String sortNo);

    /**
     * 参数分类序号和参数序号--获取字典集合对象
     *
     * @param appName 服务名
     * @param topSort 字典名称
     * @return 返回
     */
    @GetMapping("/sort/findSelectListByCacheName")
    @ResponseBody
    ResultObject<List<SelectDTO>> findSelectListByCacheName(@RequestParam("appName") String appName,
                                                            @RequestParam("topSort") String topSort);

    /**
     * 根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param appName    服务名
     * @param topSort    字典名称
     * @param fatherSort 父级字典名称
     * @return 返回
     */
    @GetMapping("/sort/getSingleCascadeSelect")
    @ResponseBody
    ResultObject<List<SelectDTO>> getSingleCascadeSelect(@RequestParam("appName") String appName,
                                                         @RequestParam("topSort") String topSort,
                                                         @RequestParam("fatherSort") String fatherSort);

    /**
     * 根据多个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param appName         服务名
     * @param topSort         字典名称
     * @param fatherSort      父级字典名称
     * @param childrenTopSort 子级字典名称
     * @return 返回
     */
    @GetMapping("/sort/getMultipleCascadeSelect")
    @ResponseBody
    ResultObject<List<SelectDTO>> getMultipleCascadeSelect(@RequestParam("appName") String appName,
                                                           @RequestParam("topSort") String topSort,
                                                           @RequestParam("fatherSort") String fatherSort,
                                                           @RequestParam("childrenTopSort") String childrenTopSort);

}
