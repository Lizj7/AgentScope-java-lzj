package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.service.common.persistent.MenuService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author yf014
 */
@Tag(name = "菜单按钮相关", description = "MenuController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MenuController {

    private final MenuService menuService;

    @Operation(summary = "根据操作员编号，app名称获取vue菜单树")
    @GetMapping(value = "/menu/findByAppNoAndRoles")
    public ResultObject<List<AuthSysMenuInfoDTO>> findByAppNoAndRoles() {
        return ResultObject.success(menuService.findByAppNoAndRoles());
    }

    @Operation(summary = "根据操作员编号，app名称获取按钮")
    @GetMapping(value = "/menu/findButtonsByRoles")
    public ResultObject<List<String>> findButtonsByRoles() {
        return ResultObject.success(menuService.findButtonsByRoles());
    }

}
