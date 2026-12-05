package com.hzbank.risk.newsagent.dto.platform;

import java.time.LocalDateTime;
import java.util.List;

/** AgentViews 类型，封装当前模块的数据与行为。 */
public final class AgentViews {

    /** 创建业务对象并返回处理结果。 */
    private AgentViews() {}

    /** AgentView 类型，封装当前模块的数据与行为。 */
    public record AgentView(
            String id,
            String name,
            String description,
            String systemPrompt,
            String modelProvider,
            String modelName,
            Double temperature,
            int maxIterations,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String operNo,
            String roleNo,
            List<AgentBindingView> bindings,
            List<AgentMcpBindingView> mcpBindings) {}

    /** AgentBindingView 类型，封装当前模块的数据与行为。 */
    public record AgentBindingView(
            String id,
            String skillId,
            String skillVersionId,
            boolean enabled,
            String bindingRole,
            String skillType,
            String skillName,
            String skillDisplayName,
            int versionNo) {}

    /** AgentMcpBindingView 类型，封装当前模块的数据与行为。 */
    public record AgentMcpBindingView(
            String id,
            String mcpServerId,
            String mcpServerName,
            String mcpServerDisplayName,
            String transport,
            boolean enabled,
            List<String> toolAllowlist) {}
}
