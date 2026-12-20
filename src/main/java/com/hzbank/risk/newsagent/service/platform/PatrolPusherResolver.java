package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.service.common.persistent.OperNameLookup;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** 归档与实时导出共用任务发起人，不使用下载人的身份。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PatrolPusherResolver {

    private final JngAgentSessionMapper sessionMapper;
    private final Optional<OperNameLookup> operService;

    @Value("${platform.pdf.default-pusher:-}")
    private String defaultPusher;

    /** 历史报告实时渲染时只读取会话工号，避免加载状态快照。 */
    public String resolveBySessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return fallback();
        }
        try {
            JngAgentSessionEntity session = sessionMapper.selectOne(
                    new LambdaQueryWrapper<JngAgentSessionEntity>()
                            .select(JngAgentSessionEntity::getOperNo)
                            .eq(JngAgentSessionEntity::getId, sessionId.trim()));
            return session == null ? fallback() : resolveByOperNo(session.getOperNo());
        } catch (Exception e) {
            log.warn("[PDF] 查询任务发起人工号失败，使用默认推送人", e);
            return fallback();
        }
    }

    /** 查询姓名失败时优先展示有效工号，过滤平台的占位工号。 */
    public String resolveByOperNo(String operNo) {
        if (operNo == null || operNo.isBlank() || "default".equalsIgnoreCase(operNo.trim())) {
            return fallback();
        }
        String code = operNo.trim();
        try {
            return operService.map(service -> service.findOperNameByOperNo(code))
                    .map(String::trim)
                    .filter(name -> !name.isBlank())
                    .orElse(code);
        } catch (Exception e) {
            log.warn("[PDF] 查询推送人姓名失败，使用工号", e);
            return code;
        }
    }

    /** 未配置默认推送人时显示短横线。 */
    private String fallback() {
        return defaultPusher == null || defaultPusher.isBlank() ? "-" : defaultPusher.trim();
    }
}
