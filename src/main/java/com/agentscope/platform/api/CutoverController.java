package com.agentscope.platform.api;

import com.agentscope.platform.dto.CutoverReadinessView;
import com.agentscope.platform.service.CutoverService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CutoverController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/cutover")
@lombok.RequiredArgsConstructor
public class CutoverController {

    private final CutoverService cutoverService;

    /** 处理 readiness 对应的业务逻辑。 */
    @GetMapping("/readiness")
    public CutoverReadinessView readiness() {
        return cutoverService.readiness();
    }
}
