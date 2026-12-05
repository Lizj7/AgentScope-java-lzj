package com.hzbank.risk.newsagent.controller.platform;


import com.hzbank.risk.newsagent.dto.platform.RunView;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.RunCreateRequest;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.service.platform.RuntimeCommandService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** RunQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/runs")
@lombok.RequiredArgsConstructor
public class RunQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    /** 设置当前对象的配置或业务属性。 */
    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RunView createRun(@Valid @RequestBody RunCreateRequest request) {
        return commandService.createRun(request);
    }

    /** 处理 listRuns 对应的业务逻辑。 */
    @GetMapping
    public List<RunView> listRuns() {
        return queryService.listRuns();
    }
}
