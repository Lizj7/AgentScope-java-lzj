package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.RunView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/runs")
public class RunQueryController {

    private final PlatformQueryService queryService;

    public RunQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<RunView> listRuns() {
        return queryService.listRuns();
    }
}
