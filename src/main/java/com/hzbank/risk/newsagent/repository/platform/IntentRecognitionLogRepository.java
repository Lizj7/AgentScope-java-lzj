package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.IntentRecognitionLogEntity;
import com.hzbank.risk.newsagent.mapper.platform.IntentRecognitionLogMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** IntentRecognitionLog 持久层适配器。 */
@Repository
@RequiredArgsConstructor
public class IntentRecognitionLogRepository {

    private final IntentRecognitionLogMapper mapper;

    /**
     * 保存意图识别记录
     */
    public void save(IntentRecognitionLogEntity log) {
        mapper.insert(log);
    }

    /**
     * 更新意图识别记录（用于补充执行结果）
     */
    public void update(IntentRecognitionLogEntity log) {
        mapper.updateById(log);
    }

    /**
     * 按会话 ID 查询识别历史
     */
    public List<IntentRecognitionLogEntity> findByConversationId(String conversationId) {
        return mapper.selectList(new LambdaQueryWrapper<IntentRecognitionLogEntity>()
                .eq(IntentRecognitionLogEntity::getConversationId, conversationId)
                .orderByDesc(IntentRecognitionLogEntity::getCreatedAt));
    }

    /**
     * 按时间范围查询识别记录
     */
    public List<IntentRecognitionLogEntity> findByTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        return mapper.selectList(new LambdaQueryWrapper<IntentRecognitionLogEntity>()
                .ge(IntentRecognitionLogEntity::getCreatedAt, startTime)
                .le(IntentRecognitionLogEntity::getCreatedAt, endTime)
                .orderByDesc(IntentRecognitionLogEntity::getCreatedAt));
    }

    /**
     * 删除过期日志
     */
    public int deleteBefore(LocalDateTime cutoffTime) {
        return mapper.delete(new LambdaQueryWrapper<IntentRecognitionLogEntity>()
                .lt(IntentRecognitionLogEntity::getCreatedAt, cutoffTime));
    }
}
