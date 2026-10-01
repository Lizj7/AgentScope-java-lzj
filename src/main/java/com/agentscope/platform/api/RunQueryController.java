package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.RunView;
import com.agentscope.platform.api.dto.RuntimeRequests.RunCreateRequest;
import com.agentscope.platform.application.PlatformQueryService;
import com.agentscope.platform.application.RuntimeCommandService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/runs")
public class RunQueryController {

    private final PlatformQueryService queryService;

    private RuntimeCommandService commandService;

    public RunQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @Autowired(required = false)
    public void setCommandService(RuntimeCommandService commandService) {
        this.commandService = commandService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RunView createRun(@Valid @RequestBody RunCreateRequest request) {
        return commandService.createRun(request);
    }

    @GetMapping
    public List<RunView> listRuns() {
        return queryService.listRuns();
    }
}
