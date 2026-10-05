package com.agentscope.platform.api;

import com.agentscope.platform.application.ModelCatalogService;
import com.agentscope.platform.application.ModelCatalogService.ModelCatalog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/models")
public class ModelQueryController {

    private final ModelCatalogService service;

    public ModelQueryController(ModelCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ModelCatalog models() {
        return service.catalog();
    }
}
