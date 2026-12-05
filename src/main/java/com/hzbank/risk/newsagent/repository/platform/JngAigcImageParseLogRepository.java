package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.entity.platform.JngAigcImageParseLogEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAigcImageParseLogMapper;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** JngAigcImageParseLog 持久层适配器。 */
@Repository
@RequiredArgsConstructor
public class JngAigcImageParseLogRepository {

    private final JngAigcImageParseLogMapper mapper;

    /**
     * 保存 AIGC 图像识别留痕记录
     */
    public void save(JngAigcImageParseLogEntity log) {
        mapper.insert(log);
    }

    /**
     * 批量查询指定会话下 user 消息对应的 file_path（按 request_id 关联）。
     * @return Map&lt;requestId, filePath&gt;；无记录时返回空 Map
     */
    public Map<String, String> findFilePathsByConversationAndRequestIds(String conversationId, List<String> requestIds) {
        if (requestIds == null || requestIds.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<JngAigcImageParseLogEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(JngAigcImageParseLogEntity::getConversationId, conversationId)
                .in(JngAigcImageParseLogEntity::getRequestId, requestIds)
                .select(JngAigcImageParseLogEntity::getRequestId, JngAigcImageParseLogEntity::getFilePath);
        List<JngAigcImageParseLogEntity> logs = mapper.selectList(wrapper);
        return logs.stream()
                .filter(l -> l.getRequestId() != null && l.getFilePath() != null)
                .collect(Collectors.toMap(JngAigcImageParseLogEntity::getRequestId, JngAigcImageParseLogEntity::getFilePath, (a, b) -> a));
    }

    /**
     * createSession 完成后回填 agent_session_id、file_path 和 request_id。
     * <p>静默失败：仅记日志，不阻断主流程（留痕是辅助信息，不应影响业务结果）。
     */
    public void updateAgentSessionAndFilePath(Long logId, String agentSessionId, String filePath, String requestId) {
        if (logId == null) {
            return;
        }
        try {
            LambdaUpdateWrapper<JngAigcImageParseLogEntity> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(JngAigcImageParseLogEntity::getId, logId)
                    .set(JngAigcImageParseLogEntity::getAgentSessionId, agentSessionId)
                    .set(JngAigcImageParseLogEntity::getFilePath, filePath)
                    .set(JngAigcImageParseLogEntity::getRequestId, requestId);
            mapper.update(null, wrapper);
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(JngAigcImageParseLogRepository.class)
                    .error("[ImageParse] 回填 aigc_image_parse_log agent_session_id/file_path/request_id 失败 logId={}", logId, e);
        }
    }
}
