package com.hzbank.risk.newsagent.runtime.screening;

import com.fasterxml.jackson.databind.JsonNode;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobHandler;
import com.hzbank.risk.newsagent.service.screening.CustomerScreeningService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 阶段四异步客户排查受控工具处理器（{@code ExecuteCustomerScreening}）。
 *
 * <p>仅当智能体编排的 {@code WorkflowSpec.exit_requires.tools} 显式声明本工具名时，
 * 才由 {@code AsyncServiceJobRegistry} 按需挂载为外部异步工具。
 */
@Component
@RequiredArgsConstructor
public class ExecuteCustomerScreeningJobHandler implements AsyncServiceJobHandler {

    /** 固定受控工具名称。 */
    public static final String TOOL_NAME = "ExecuteCustomerScreening";

    private final CustomerScreeningService customerScreeningService;

    /** 返回固定工具名 {@code ExecuteCustomerScreening}。 */
    @Override
    public String toolName() {
        return TOOL_NAME;
    }

    /** 返回面向模型的工具说明。 */
    @Override
    public String description() {
        return "Execute deterministic five-step customer risk screening asynchronously from the Stage 3 "
                + "transmission JSON file (default work/transmission_output.json), verify all candidates "
                + "against the bank risk profile snapshot, write full results to work/screening_result.json "
                + "with SHA-256 fingerprint, and return a compact summary.";
    }

    /** 返回工具 JSON Schema 入参定义。 */
    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "transmission_artifact_ref", Map.of(
                                "type", "string",
                                "description", "Relative file reference to Stage 3 transmission JSON "
                                        + "(default: work/transmission_output.json).")));
    }

    /** 【异步执行 | asyncServiceJobExecutor】执行五步客户排查并落盘结果文件。 */
    @Override
    public AsyncJobOutcome execute(AsyncJobContext ctx, JsonNode request) {
        String ref = request == null ? null : request.path("transmission_artifact_ref").asText(null);
        return customerScreeningService.execute(ctx, ref);
    }

    /** 排查完成后恢复轮仅需只读工作区完成报告撰写与落库，无需保留容器沙箱。 */
    @Override
    public boolean requiresSandboxOnResume(String currentStage) {
        return false;
    }
}
