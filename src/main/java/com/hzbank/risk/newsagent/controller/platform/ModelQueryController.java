package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.service.platform.ModelCatalogService;
import com.hzbank.risk.newsagent.service.platform.ModelCatalogService.ModelCatalog;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ModelQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/models")
@lombok.RequiredArgsConstructor
public class ModelQueryController {

    private final ModelCatalogService service;

    /** 处理 models 对应的业务逻辑。 */
    @GetMapping
    public ModelCatalog models() {
        return service.catalog();
    }
}
