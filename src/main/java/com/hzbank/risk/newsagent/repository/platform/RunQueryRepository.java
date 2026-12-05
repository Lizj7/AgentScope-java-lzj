package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.dto.platform.RunView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** 智能体运行记录只读仓储（单表查询统一使用 MyBatis-Plus Wrapper）。 */
@Repository
@lombok.RequiredArgsConstructor
public class RunQueryRepository {

    private final JngAgentRunMapper jngAgentRunMapper;

    /** 查询最近创建的 100 条运行记录。 */
    public List<RunView> findRecent() {
        return jngAgentRunMapper
                .selectList(
                        new LambdaQueryWrapper<JngAgentRunEntity>()
                                .orderByDesc(JngAgentRunEntity::getCreatedAt)
                                .last("LIMIT 100"))
                .stream()
                .map(RunQueryRepository::mapRun)
                .toList();
    }

    /** 按运行 ID 查询单条运行记录。 */
    public Optional<RunView> findById(String runId) {
        return Optional.ofNullable(jngAgentRunMapper.selectById(runId))
                .map(RunQueryRepository::mapRun);
    }

    private static RunView mapRun(JngAgentRunEntity data) {
        return new RunView(
                data.getId(),
                data.getAgentId(),
                data.getRunType(),
                data.getStatus(),
                data.getInputText(),
                data.getOutputText(),
                data.getErrorMessage(),
                data.getModelName(),
                data.getStartedAt(),
                data.getFinishedAt(),
                data.getCreatedAt());
    }
}
