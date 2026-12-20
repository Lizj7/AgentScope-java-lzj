package com.hzbank.risk.newsagent.runtime.async;

import io.agentscope.core.tool.ToolBase;

/** 同步内置工具扩展点，按当前智能体的工作流声明创建实例。 */
public interface ControlledToolProvider {
    /** 对应 exit_requires.tools 中的名称。 */
    String toolName();

    /** 为当前工具箱创建工具。 */
    ToolBase createTool();
}
