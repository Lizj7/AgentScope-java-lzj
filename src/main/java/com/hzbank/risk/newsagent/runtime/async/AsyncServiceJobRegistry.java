package com.hzbank.risk.newsagent.runtime.async;

import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator.WorkflowSpec;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.Toolkit;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** 启动时校验唯一名称。每个工具箱只挂载固定工作流声明的受控工具。 */
@Component
public final class AsyncServiceJobRegistry {
    private final Map<String, AsyncServiceJobHandler> handlers = new LinkedHashMap<>();
    private final Map<String, Supplier<ToolBase>> factories = new LinkedHashMap<>();

    /** 收集异步处理器和同步工具提供者。 */
    public AsyncServiceJobRegistry(List<AsyncServiceJobHandler> jobs, List<ControlledToolProvider> providers) {
        for (var handler : jobs) {
            register(handler.toolName(), () -> new AsyncServiceTool(handler));
            handlers.put(handler.toolName(), handler);
        }
        providers.forEach(provider -> register(provider.toolName(), provider::createTool));
    }

    /** 拒绝歧义映射及人工检查点名称冲突。 */
    private void register(String name, Supplier<ToolBase> factory) {
        if (name == null || name.isBlank() || "RequestHumanInput".equals(name)
                || factories.putIfAbsent(name, factory) != null) {
            throw new IllegalArgumentException("Invalid or duplicate controlled tool: " + name);
        }
    }

    /** 按名称取得处理器，未知名称禁止执行。 */
    public AsyncServiceJobHandler require(String name) {
        var handler = handlers.get(name);
        if (handler == null) {
            throw new IllegalStateException("Unregistered async tool: " + name);
        }
        return handler;
    }

    /** 所有受控回执均需保留。 */
    public Set<String> names() {
        return Set.copyOf(factories.keySet());
    }

    /** 扫描全部阶段并去重，不覆盖现有 MCP 或平台内置工具。 */
    public void mount(Toolkit toolkit, WorkflowSpec spec) {
        if (spec == null) {
            return;
        }
        var declared = new LinkedHashSet<String>();
        for (var stage : spec.stages().values()) {
            if (stage.exitRequires() != null && stage.exitRequires().tools() != null) {
                declared.addAll(stage.exitRequires().tools());
            }
        }
        declared.retainAll(factories.keySet());
        for (String name : declared) {
            ToolBase tool = factories.get(name).get();
            if (!name.equals(tool.getName()) || toolkit.getToolNames().contains(name)) {
                throw new IllegalStateException("Conflicting controlled tool: " + name);
            }
            toolkit.registerAgentTool(tool);
        }
    }
}
