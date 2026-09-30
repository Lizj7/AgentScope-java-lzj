package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.application.PlatformQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/skills")
public class SkillQueryController {

    private final PlatformQueryService queryService;

    public SkillQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<SkillView> listSkills() {
        return queryService.listSkills();
    }

    @GetMapping("/{skillId}")
    public SkillView getSkill(@PathVariable String skillId) {
        return queryService.getSkill(skillId);
    }
}
