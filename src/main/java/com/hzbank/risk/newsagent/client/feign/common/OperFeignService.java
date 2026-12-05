package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.OperFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoOperatorDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodePostDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "operFeignService", value = "micro-risk-auth-check", fallbackFactory = OperFeignServiceImpl.class)
public interface OperFeignService {

    /**
     * 根据操作员编号获取操作员基本信息
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    @GetMapping("/oper/findOperByOperNo")
    @ResponseBody
    ResultObject<OperBaseInfoDTO> findOperByOperNo(@RequestParam("operNo") String operNo);

    /**
     * 根据操作员号集合查询操作员信息
     *
     * @param operNos 操作员号集合
     * @return 返回
     */
    @GetMapping("/oper/findOperByOperNos")
    @ResponseBody
    ResultObject<List<OperBaseInfoDTO>> findOperByOperNos(@RequestParam("operNos") List<String> operNos);

    /**
     * 根据操作员编号得到操作员名称
     *
     * @param operNo 操作员编号
     * @return 返回 返回
     */
    @GetMapping("/oper/findOperNameByOperNo")
    @ResponseBody
    ResultObject<String> findOperNameByOperNo(@RequestParam("operNo") String operNo);

    /**
     * 查询操作员应用岗位
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    @GetMapping("/oper/findAppPosCodeByOperNo")
    @ResponseBody
    ResultObject<List<String>> findAppPosCodeByOperNo(@RequestParam("operNo") String operNo);

    /**
     * 当appPosCode不为空，nodeNo为空，根据应用岗位查询操作员编号集合
     * 当appPosCode为空，nodeNo不为空，根据机构号查询操作员编号集合
     * 当appPosCode和nodeNo都不为空，根据应用岗位和机构号查询操作员编号集合
     * 当appPosCode和nodeNo都为空则返回空
     *
     * @param appPosCode 应用岗位
     * @param nodeNo     机构号
     * @return 返回
     */
    @GetMapping("/oper/findOperatorNoByAppPosCode")
    @ResponseBody
    ResultObject<List<String>> findOperatorNoByAppPosCode(@RequestParam("appPosCode") String appPosCode,
                                                          @RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查询机构下所有操作员
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/oper/findOperByNodeNo")
    @ResponseBody
    ResultObject<List<OperBaseInfoDTO>> findOperByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号集合和基础岗位集合查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodePostDto 机构号岗位参数
     * @return 返回
     */
    @PostMapping("/oper/findOperatorsByNodeNoAndBasePos")
    @ResponseBody
    ResultObject<List<BsgSsoOperatorDTO>> findOperatorsByNodeNoAndBasePos(@RequestBody NodePostDTO nodePostDto);

    /**
     * 根据机构号集合和应用岗位集合查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodePostDto 机构号岗位参数
     * @return 返回
     */
    @PostMapping("/oper/findOperatorsByNodeNoAndAppPos")
    @ResponseBody
    ResultObject<List<BsgSsoOperatorDTO>> findOperatorsByNodeNoAndAppPos(@RequestBody NodePostDTO nodePostDto);

}
