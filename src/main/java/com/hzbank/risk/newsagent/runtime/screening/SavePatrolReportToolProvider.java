package com.hzbank.risk.newsagent.runtime.screening;

import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.runtime.async.ControlledToolProvider;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import io.agentscope.core.tool.ToolBase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {@code SavePatrolReport} 同步受控内置工具提供者。
 *
 * <p>仅当智能体编排 {@code WorkflowSpec.exit_requires.tools} 显式声明 {@code SavePatrolReport} 时，
 * 由 {@code AsyncServiceJobRegistry} 按需创建并挂载至当前智能体工具箱。
 */
@Component
@RequiredArgsConstructor
public class SavePatrolReportToolProvider implements ControlledToolProvider {

    private final NewsPatrolService newsPatrolService;
    private final AsyncServiceJobRepository asyncServiceJobRepository;
    private final BsgNewsPatrolReportMapper patrolReportMapper;

    /** 返回固定受控工具名称 {@code SavePatrolReport}。 */
    @Override
    public String toolName() {
        return SavePatrolReportTool.TOOL_NAME;
    }

    /** 为当前工具箱创建独立的 {@link SavePatrolReportTool} 实例。 */
    @Override
    public ToolBase createTool() {
        return new SavePatrolReportTool(newsPatrolService, asyncServiceJobRepository, patrolReportMapper);
    }
}
