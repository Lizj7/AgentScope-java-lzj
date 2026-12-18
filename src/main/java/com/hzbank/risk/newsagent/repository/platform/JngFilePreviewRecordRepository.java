package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.JngFilePreviewRecordEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngFilePreviewRecordMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

/** JngFilePreviewRecord 持久层适配器：文档中台预览流水。 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class JngFilePreviewRecordRepository {

    private final JngFilePreviewRecordMapper mapper;

    /**
     * 保存文档中台预览流水留痕。
     * <p>静默失败：写库异常仅记 error 日志，不向上抛出（留痕是辅助信息，不应影响业务结果）。
     */
    public void save(JngFilePreviewRecordEntity record) {
        try {
            mapper.insert(record);
        } catch (Exception e) {
            log.error("[FilePreview] 留痕写入 jng_file_preview_record 失败 conversationId={} sessionId={} fileName={}",
                    record.getConversationId(), record.getSessionId(), record.getFileName(), e);
        }
    }

    /**
     * 按 (conversationId, sessionId, fileName) 精确查询最近一条留痕记录。
     * <p>同一会话同一任务同一文件可能有多条历史，按 id 倒序取最新一条；无记录返回 null。
     */
    public JngFilePreviewRecordEntity findByConversationAndSessionAndFile(
            String conversationId, String sessionId, String fileName) {
        LambdaQueryWrapper<JngFilePreviewRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(JngFilePreviewRecordEntity::getConversationId, conversationId)
                .eq(JngFilePreviewRecordEntity::getSessionId, sessionId)
                .eq(JngFilePreviewRecordEntity::getFileName, fileName)
                .orderByDesc(JngFilePreviewRecordEntity::getId)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    /**
     * 按 fileId 精确查询最近一条记录（callbackQuery / downloadFileByFileId 使用）。
     * <p>按 id 倒序取最新一条；无记录返回 null。
     */
    public JngFilePreviewRecordEntity findByFileId(String fileId) {
        LambdaQueryWrapper<JngFilePreviewRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(JngFilePreviewRecordEntity::getFileId, fileId)
                .orderByDesc(JngFilePreviewRecordEntity::getId)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }
}
