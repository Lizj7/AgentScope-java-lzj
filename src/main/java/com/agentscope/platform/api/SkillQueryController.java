package com.agentscope.platform.api;



import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.service.PlatformQueryService;
import com.agentscope.platform.service.SkillDeletionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** SkillQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/skills")
@lombok.RequiredArgsConstructor
public class SkillQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    private final SkillDeletionService deletions;

    /** 处理 listSkills 对应的业务逻辑。 */
    @GetMapping
    public List<SkillView> listSkills() {
        return queryService.listSkills();
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{skillId}")
    public SkillView getSkill(@PathVariable String skillId) {
        return queryService.getSkill(skillId);
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SkillView createSkill(@Valid @RequestBody SkillCreateRequest request) {
        return commandService.createSkill(request);
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping("/{skillId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillVersionView createVersion(
            @PathVariable String skillId, @Valid @RequestBody SkillVersionCreateRequest request) {
        return commandService.createSkillVersion(skillId, request);
    }

    /** 按业务约束删除目标资源。 */
    @DeleteMapping("/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable String skillId) {
        deletions.deleteSkill(skillId);
    }

    /** 按业务约束删除目标资源。 */
    @DeleteMapping("/{skillId}/versions/{versionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVersion(@PathVariable String skillId, @PathVariable String versionId) {
        deletions.deleteVersion(skillId, versionId);
    }
}
