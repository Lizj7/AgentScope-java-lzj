package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.api.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.application.PlatformCommandService;
import com.agentscope.platform.application.PlatformQueryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import com.agentscope.platform.application.SkillDeletionService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/skills")
public class SkillQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    private final SkillDeletionService deletions;

    public SkillQueryController(
            PlatformQueryService queryService,
            PlatformCommandService commandService, SkillDeletionService deletions) {
        this.queryService = queryService;
        this.commandService = commandService;
        this.deletions = deletions;
    }

    @GetMapping
    public List<SkillView> listSkills() {
        return queryService.listSkills();
    }

    @GetMapping("/{skillId}")
    public SkillView getSkill(@PathVariable String skillId) {
        return queryService.getSkill(skillId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SkillView createSkill(@Valid @RequestBody SkillCreateRequest request) {
        return commandService.createSkill(request);
    }

    @PostMapping("/{skillId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillVersionView createVersion(
            @PathVariable String skillId,
            @Valid @RequestBody SkillVersionCreateRequest request) {
        return commandService.createSkillVersion(skillId, request);
    }
    @DeleteMapping("/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable String skillId) {
        deletions.deleteSkill(skillId);
    }

    @DeleteMapping("/{skillId}/versions/{versionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVersion(@PathVariable String skillId, @PathVariable String versionId) {
        deletions.deleteVersion(skillId, versionId);
    }

}
