package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.domain.port.DatabaseHealthPort;
import com.agentscope.platform.persistence.mapper.DatabaseHealthMapper;

import org.springframework.stereotype.Repository;

import java.util.Map;

/** MybatisDatabaseHealthAdapter 类型，封装当前模块的数据与行为。 */
@Repository
@lombok.RequiredArgsConstructor
public class MybatisDatabaseHealthAdapter implements DatabaseHealthPort {

    private final DatabaseHealthMapper databaseHealthMapper;

    /** 处理 checkConnectivity 对应的业务逻辑。 */
    @Override
    public void checkConnectivity() {
        databaseHealthMapper.checkConnectivity(Map.of());
    }
}
