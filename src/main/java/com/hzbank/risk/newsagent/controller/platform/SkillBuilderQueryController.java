package com.hzbank.risk.newsagent.controller.platform;




import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderAssetView;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderSessionView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.service.platform.SkillBuilderCommandService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** SkillBuilderQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/skill-builder/sessions")
@lombok.RequiredArgsConstructor
public class SkillBuilderQueryController {

    private final PlatformQueryService queryService;

    private final SkillBuilderCommandService commandService;

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderSessionView createSession(
            @Valid @RequestBody SkillBuilderCreateRequest request) {
        return commandService.createSession(request);
    }

    /** 处理 listSessions 对应的业务逻辑。 */
    @GetMapping
    public List<SkillBuilderSessionView> listSessions() {
        return queryService.listSkillBuilderSessions();
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{sessionId}")
    public SkillBuilderSessionView getSession(@PathVariable String sessionId) {
        return queryService.getSkillBuilderSession(sessionId);
    }

    /** 处理 sendMessage 对应的业务逻辑。 */
    @PostMapping("/{sessionId}/messages")
    public SkillBuilderSessionView sendMessage(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderMessageRequest request) {
        return commandService.sendMessage(sessionId, request);
    }

    /** 更新目标记录的业务状态。 */
    @PutMapping("/{sessionId}/draft")
    public SkillBuilderSessionView updateDraft(
            @PathVariable String sessionId, @Valid @RequestBody SkillBuilderDraftRequest request) {
        return commandService.updateDraft(sessionId, request);
    }

    /** 处理 addAsset 对应的业务逻辑。 */
    @PostMapping(value = "/{sessionId}/assets", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderAssetView addAsset(
            @PathVariable String sessionId, @Valid @RequestBody SkillBuilderAssetRequest request) {
        return commandService.addAsset(sessionId, request);
    }

    /** 按业务约束删除目标资源。 */
    @DeleteMapping("/{sessionId}/assets/{assetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAsset(@PathVariable String sessionId, @PathVariable String assetId) {
        commandService.deleteAsset(sessionId, assetId);
    }

    /** 处理 publish 对应的业务逻辑。 */
    @PostMapping("/{sessionId}/publish")
    public SkillView publish(
            @PathVariable String sessionId,
            @Valid @RequestBody SkillBuilderPublishRequest request) {
        return commandService.publish(sessionId, request);
    }
}
