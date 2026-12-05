package com.hzbank.risk.newsagent.repository.platform;

import com.hzbank.risk.newsagent.domain.platform.port.DatabaseHealthPort;
import com.hzbank.risk.newsagent.mapper.platform.DatabaseHealthMapper;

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
        databaseHealthMapper.checkConnectivity();
    }
}
