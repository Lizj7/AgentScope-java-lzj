package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.huiyan.HuiYanResponse;
import com.hzbank.risk.newsagent.service.common.persistent.HuiYanService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 慧眼控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 * 下游为 GET 接口，仅固定 root_type 与 header dataId，无业务入参；MCP tool 直接调用即可。
 *
 * @author cbow
 */
@Tag(name = "慧眼", description = "HuiYanController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class HuiYanController {

    private final HuiYanService huiYanService;

    /**
     * 查询热门消息数据
     *
     * @return 产品报文
     */
    @Operation(summary = "慧眼-热门消息数据查询")
    @PostMapping(value = "/whiteList/mcp/huiyan/search")
    public ResultObject<HuiYanResponse> search() {
        return ResultObject.success(huiYanService.getData());
    }

}
