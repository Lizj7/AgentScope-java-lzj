package com.hzbank.risk.newsagent.controller.platform;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.extern.slf4j.Slf4j;

/**
 * 外部探活接口控制器。
 * 命中 AuthJetInterceptor 白名单，免 SSO token 校验。
 */
@RestController
@RequestMapping
@Slf4j
public class OuterfaceHealthController {

    /** 外部探活：GET /actuator/health（走白名单免鉴权）。 */
    @GetMapping("/actuator/health")
    public Boolean health() {
        log.info("/actuator/health 探活");
        return true;
    }
}
