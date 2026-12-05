package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.dto.common.OperEssentialInfoDTO;
import com.hzbank.risk.newsagent.service.common.persistent.LoginService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author yf014
 */
@Tag(name = "登入相关", description = "LoginController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LoginController {

    private final LoginService loginService;

    @Operation(summary = "获取操作员基本信息")
    @GetMapping(value = "/login/getOperBaseInfo")
    public ResultObject<OperEssentialInfoDTO> getOperBaseInfo(HttpServletRequest httpServletRequest) {
        return ResultObject.success(loginService.getOperEssentialInfo());
    }

    @Operation(summary = "获取系统名称")
    @GetMapping(value = "/login/getApplicationName")
    public ResultObject<String> getApplicationName() {
        return ResultObject.success(loginService.getApplicationName());
    }

    @Operation(summary = "获取管理系统sessionId")
    @GetMapping(value = "/login/getSessionId")
    public ResultObject<String> getSessionId(HttpServletResponse httpServletResponse) {
        return ResultObject.success(loginService.getSessionId(httpServletResponse));
    }

}
