package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.CutoverReadinessView;
import com.agentscope.platform.application.CutoverService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cutover")
public class CutoverController {

    private final CutoverService cutoverService;

    public CutoverController(CutoverService cutoverService) {
        this.cutoverService = cutoverService;
    }

    @GetMapping("/readiness")
    public CutoverReadinessView readiness() {
        return cutoverService.readiness();
    }
}
