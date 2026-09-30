package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/skill-builder/sessions")
public class SkillBuilderQueryController {

    private final PlatformQueryService queryService;

    public SkillBuilderQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<SkillBuilderSessionView> listSessions() {
        return queryService.listSkillBuilderSessions();
    }

    @GetMapping("/{sessionId}")
    public SkillBuilderSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSkillBuilderSession(sessionId);
    }
}
