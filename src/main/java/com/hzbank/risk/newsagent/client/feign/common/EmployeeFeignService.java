package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.EmployeeFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @author yf014
 */
@FeignClient(contextId = "employeeFeignService", value = "micro-risk-auth-check", fallbackFactory = EmployeeFeignServiceImpl.class)
public interface EmployeeFeignService {

    /**
     * 根据员工号查询员工信息
     *
     * @param emplNo 员工号
     * @return 返回
     */
    @GetMapping("/empl/findEmplByEmplNo")
    @ResponseBody
    ResultObject<BsgSsoEmplDTO> findEmplByEmplNo(@RequestParam("emplNo") String emplNo);

    /**
     * 根据操作员号查询员工信息
     *
     * @param operNo 操作员号
     * @return 返回
     */
    @GetMapping("/empl/findEmplByOperNo")
    @ResponseBody
    ResultObject<BsgSsoEmplDTO> findEmplByOperNo(@RequestParam("operNo") String operNo);

}
