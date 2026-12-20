package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.IntakeMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.entity.platform.JngAigcImageParseLogEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAigcImageParseLogMapper;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
    public Map<String, String> findFilePathsByConversationAndRequestIds(
            String conversationId, List<String> requestIds) {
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
                .collect(Collectors.toMap(JngAigcImageParseLogEntity::getRequestId,
                        JngAigcImageParseLogEntity::getFilePath, (a, b) -> a));
    }

    /** 最新失败消息原位重试时只能读取本轮已绑定的识别结果。 */
    public String requireRecognizedText(String conversationId, String requestId, String filePath) {
        var row = mapper.selectOne(new LambdaQueryWrapper<JngAigcImageParseLogEntity>()
                .select(JngAigcImageParseLogEntity::getResultText)
                .eq(JngAigcImageParseLogEntity::getConversationId, conversationId)
                .eq(JngAigcImageParseLogEntity::getRequestId, requestId)
                .eq(JngAigcImageParseLogEntity::getFilePath, filePath)
                .eq(JngAigcImageParseLogEntity::getExecutionStatus, "success")
                .orderByAsc(JngAigcImageParseLogEntity::getId).last("LIMIT 1"));
        if (row == null || row.getResultText() == null || row.getResultText().isBlank()) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, IntakeMessages.INVALID_ATTACHMENT);
        }
        return row.getResultText();
    }

    /** 附件身份与消息在同一事务中保存，回填失败时不能提交无法安全重放的任务。 */
    public void updateAgentSessionAndFilePath(Long logId, String agentSessionId, String filePath, String requestId) {
        var wrapper = new LambdaUpdateWrapper<JngAigcImageParseLogEntity>();
        wrapper.eq(JngAigcImageParseLogEntity::getId, logId)
                .isNull(JngAigcImageParseLogEntity::getRequestId)
                .set(JngAigcImageParseLogEntity::getAgentSessionId, agentSessionId)
                .set(JngAigcImageParseLogEntity::getFilePath, filePath)
                .set(JngAigcImageParseLogEntity::getRequestId, requestId);
        if (mapper.update(null, wrapper) != 1) {
            throw new ApiRequestException(HttpStatus.CONFLICT, IntakeMessages.INVALID_ATTACHMENT);
        }
    }
}
