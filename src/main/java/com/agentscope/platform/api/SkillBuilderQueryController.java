package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.application.PlatformQueryService;
import com.agentscope.platform.application.SkillBuilderCommandService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/skill-builder/sessions")
public class SkillBuilderQueryController {

    private final PlatformQueryService queryService;

    private final SkillBuilderCommandService commandService;

    public SkillBuilderQueryController(
            PlatformQueryService queryService,
            SkillBuilderCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderSessionView createSession(
            @Valid @RequestBody SkillBuilderCreateRequest request) {
        return commandService.createSession(request);
    }

    @GetMapping
    public List<SkillBuilderSessionView> listSessions() {
        return queryService.listSkillBuilderSessions();
    }

    @GetMapping("/{sessionId}")
    public SkillBuilderSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSkillBuilderSession(sessionId);
    }

    @PostMapping("/{sessionId}/messages")
    public SkillBuilderSessionView sendMessage(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderMessageRequest request) {
        return commandService.sendMessage(sessionId, request);
    }

    @PutMapping("/{sessionId}/draft")
    public SkillBuilderSessionView updateDraft(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderDraftRequest request) {
        return commandService.updateDraft(sessionId, request);
    }

    @PostMapping(value = "/{sessionId}/assets", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderAssetView addAsset(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderAssetRequest request) {
        return commandService.addAsset(sessionId, request);
    }

    @DeleteMapping("/{sessionId}/assets/{assetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAsset(
            @PathVariable String sessionId,
            @PathVariable String assetId) {
        commandService.deleteAsset(sessionId, assetId);
    }

    @PostMapping("/{sessionId}/publish")
    public SkillView publish(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderPublishRequest request) {
        return commandService.publish(sessionId, request);
    }
}
