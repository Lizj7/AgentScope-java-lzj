package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.RunView;
import com.agentscope.platform.persistence.entity.JngAgentRunEntity;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** RunQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class RunQueryRepository {

    private final JngAgentRunMapper jngAgentRunMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<RunView> findRecent() {
        return jngAgentRunMapper.findRecent(Map.of()).stream()
                .map(RunQueryRepository::mapRun)
                .toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<RunView> findById(String runId) {

        return jngAgentRunMapper.findById(Map.of("id", runId)).stream()
                .map(RunQueryRepository::mapRun)
                .toList()
                .stream()
                .findFirst();
    }

    /** 将类型化持久对象转换为业务视图。 */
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
