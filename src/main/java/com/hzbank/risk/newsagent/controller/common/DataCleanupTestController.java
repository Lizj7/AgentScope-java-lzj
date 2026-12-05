package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.service.common.persistent.DataCleanupService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 数据清理测试接口，仅用于本地调用验证。 */
@Tag(name = "数据清理测试", description = "DataCleanupTestController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class DataCleanupTestController {

    private final DataCleanupService dataCleanupService;

    /** 手动触发智能体运行事件清理。 */
    @Operation(hidden = true)
    @PostMapping("/dataCleanup/test/agentRunEvent")
    public ResultObject<Integer> testAgentRunEventCleanup() {
        log.info("手动触发智能体运行事件清理");
        int deleted = dataCleanupService.agentRunEventCleanup();
        return ResultObject.success(deleted);
    }

    /** 手动触发 NAS 临时文件清理。 */
    @Operation(hidden = true)
    @PostMapping("/dataCleanup/test/agentNasTmp")
    public ResultObject<Integer> testAgentNasTmpCleanup() {
        log.info("手动触发 NAS 临时文件清理");
        int deleted = dataCleanupService.agentNasTmpCleanup();
        return ResultObject.success(deleted);
    }
}
